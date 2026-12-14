package vn.edu.utc.rag.service.chat;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.*;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.utc.rag.configuration.security.Access;
import vn.edu.utc.rag.configuration.validation.Input;
import vn.edu.utc.rag.exception.ApiException;
import vn.edu.utc.rag.mapper.common.EntityMapper;
import vn.edu.utc.rag.persistence.entity.MessageCitationsEntity;
import vn.edu.utc.rag.persistence.entity.MessagesEntity;
import vn.edu.utc.rag.persistence.repository.ConversationsRepository;
import vn.edu.utc.rag.persistence.repository.DocumentRevisionsRepository;
import vn.edu.utc.rag.persistence.repository.MessageCitationsRepository;
import vn.edu.utc.rag.persistence.repository.MessagesRepository;

@Service
@Transactional()
public class ChatPersistenceService {

  private final Access access;

  public ChatPersistenceService(
      Access access,
      EntityMapper views,
      MessagesRepository messagesJpa,
      MessageCitationsRepository messageCitationsJpa,
      ConversationsRepository conversationsJpa,
      DocumentRevisionsRepository documentRevisionsJpa) {
    this.access = access;
    this.views = views;
    this.messagesJpa = messagesJpa;
    this.messageCitationsJpa = messageCitationsJpa;
    this.conversationsJpa = conversationsJpa;
    this.documentRevisionsJpa = documentRevisionsJpa;
  }

  public Map<String, Object> message(UUID conversation, UUID id) {
    var row = findMessagesForMessage(Map.of("id", id, "c", conversation));
    row.put("citations", findMessageCitationsForMessage(Map.of("id", id)));
    return row;
  }

  public Map<String, Object> replay(UUID conversation, UUID clientId, String content) {
    var rows = findMessagesForReplay(Map.of("id", clientId));
    if (rows.isEmpty()) return null;
    var old = rows.getFirst();
    if (!conversation.toString().equals(old.get("conversation_id"))
        || !content.equals(old.get("body"))
        || !"USER".equals(old.get("author_type")))
      throw new ApiException(
          409, "CLIENT_MESSAGE_ID_CONFLICT", "Message ID was already used with different content.");
    var answer = findMessagesForReplay2(Map.of("id", clientId));
    return Map.of(
        "user_message",
        message(conversation, clientId),
        "assistant_message",
        message(conversation, UUID.fromString(answer.get("id").toString())));
  }

  @Transactional
  public Map<String, Object> save(
      UUID conversation,
      UUID clientId,
      String question,
      String answer,
      List<Map<String, Object>> chunks,
      HttpServletRequest req) {
    String answerStatus = chunks.isEmpty() ? "INSUFFICIENT_EVIDENCE" : "ANSWERED";
    return saveTurn(conversation, clientId, question, answer, chunks, answerStatus, req);
  }

  @Transactional
  public Map<String, Object> saveConversationalReply(
      UUID conversation,
      UUID clientId,
      String question,
      String answer,
      HttpServletRequest req) {
    return saveTurn(conversation, clientId, question, answer, List.of(), "ANSWERED", req);
  }

  private Map<String, Object> saveTurn(
      UUID conversation,
      UUID clientId,
      String question,
      String answer,
      List<Map<String, Object>> chunks,
      String answerStatus,
      HttpServletRequest req) {
    findConversationsForSave(Map.of("id", conversation));
    access.own("conversations", conversation, req);
    var replay = replay(conversation, clientId, question);
    if (replay != null) return Map.of("replayed", true, "turn", replay);
    for (var chunk : chunks)
      findDocumentRevisionsForSave(Map.of("id", Input.id(chunk.get("revision_id"))));
    var pos = findMessagesForSave(Map.of("c", conversation));
    int position = ((Number) pos.get("n")).intValue();
    UUID assistant = UUID.randomUUID();
    applyMessagesForSave(
        Map.of("id", clientId, "c", conversation, "p", position, "body", question));
    applyMessagesForSave2(
        Map.of(
            "id",
            assistant,
            "c",
            conversation,
            "p",
            position + 1,
            "body",
            answer,
            "status",
            answerStatus,
            "reply",
            clientId));
    int n = 0;
    for (var chunk : chunks) {
      var args = new HashMap<String, Object>();
      args.put("m", assistant);
      args.put("p", ++n);
      args.put("id", Input.id(chunk.get("id")));
      args.put("title", chunk.get("title"));
      args.put("url", chunk.get("official_url"));
      args.put("year", chunk.get("admission_year"));
      args.put("locator", chunk.get("locator"));
      applyMessageCitationsForSave(args);
    }
    applyConversationsForSave(
        Map.of(
            "id", conversation, "title", question.substring(0, Math.min(100, question.length()))));
    return Map.of(
        "replayed",
        false,
        "turn",
        Map.of(
            "user_message",
            message(conversation, clientId),
            "assistant_message",
            message(conversation, assistant)));
  }

  private Map<String, Object> findMessagesForMessage(Map<String, ?> parameters) {
    var result =
        messagesJpa.findByIdAndConversationId(
            (UUID) views.value(parameters, "id", UUID.class),
            (UUID) views.value(parameters, "c", UUID.class));
    return result
        .map(
            e ->
                views.project(
                    e, "id,author_type AS author,body AS content,created_at,answer_status"))
        .orElseThrow(ApiException::missing);
  }

  private final EntityMapper views;

  private final MessagesRepository messagesJpa;

  private List<Map<String, Object>> findMessageCitationsForMessage(Map<String, ?> parameters) {
    var result =
        messageCitationsJpa.findAllByMessageIdOrderByPositionAsc(
            (UUID) views.value(parameters, "id", UUID.class));
    var rows =
        result.stream()
            .map(
                e ->
                    views.project(
                        e, "source_title AS title,source_url AS url,source_year AS year,locator"))
            .toList();
    return rows;
  }

  private final MessageCitationsRepository messageCitationsJpa;

  private List<Map<String, Object>> findMessagesForReplay(Map<String, ?> parameters) {
    var result = messagesJpa.findById((UUID) views.value(parameters, "id", UUID.class));
    return result.stream()
        .map(e -> views.project(e, "id,conversation_id,body,author_type"))
        .toList();
  }

  private Map<String, Object> findMessagesForReplay2(Map<String, ?> parameters) {
    var result = messagesJpa.findAllByReplyToId((UUID) views.value(parameters, "id", UUID.class));
    return result.stream()
        .findFirst()
        .map(e -> views.project(e, "id"))
        .orElseThrow(ApiException::missing);
  }

  private Map<String, Object> findConversationsForSave(Map<String, ?> parameters) {
    var result = conversationsJpa.findLockedById((UUID) views.value(parameters, "id", UUID.class));
    return result.map(e -> views.project(e, "id")).orElseThrow(ApiException::missing);
  }

  private final ConversationsRepository conversationsJpa;

  private Map<String, Object> findDocumentRevisionsForSave(Map<String, ?> parameters) {
    var result =
        documentRevisionsJpa.findByIdAndStatusAndSourceVerifiedTrueAndRevokedAtIsNull(
            (Long) views.value(parameters, "id", Long.class), "PUBLISHED");
    return result.map(e -> views.project(e, "r.id")).orElseThrow(ApiException::missing);
  }

  private final DocumentRevisionsRepository documentRevisionsJpa;

  private Map<String, Object> findMessagesForSave(Map<String, ?> parameters) {
    var result = messagesJpa.nextMessagePosition((UUID) views.value(parameters, "c", UUID.class));
    return Map.of("n", result);
  }

  private int applyMessagesForSave(Map<String, ?> parameters) {
    var entity = new MessagesEntity();
    entity.setId((UUID) views.value(parameters, "id", UUID.class));
    entity.setConversationId((UUID) views.value(parameters, "c", UUID.class));
    entity.setPosition((Integer) views.value(parameters, "p", Integer.class));
    entity.setAuthorType("USER");
    entity.setBody((String) views.value(parameters, "body", String.class));
    entity.setCreatedAt(Instant.now());
    var saved = messagesJpa.saveAndFlush(entity);
    return 1;
  }

  private int applyMessagesForSave2(Map<String, ?> parameters) {
    var entity = new MessagesEntity();
    entity.setId((UUID) views.value(parameters, "id", UUID.class));
    entity.setConversationId((UUID) views.value(parameters, "c", UUID.class));
    entity.setPosition((Integer) views.value(parameters, "p", Integer.class));
    entity.setAuthorType("ASSISTANT");
    entity.setBody((String) views.value(parameters, "body", String.class));
    entity.setCreatedAt(Instant.now());
    entity.setAnswerStatus((String) views.value(parameters, "status", String.class));
    entity.setReplyToId((UUID) views.value(parameters, "reply", UUID.class));
    var saved = messagesJpa.saveAndFlush(entity);
    return 1;
  }

  private int applyMessageCitationsForSave(Map<String, ?> parameters) {
    var entity = new MessageCitationsEntity();
    entity.setMessageId((UUID) views.value(parameters, "m", UUID.class));
    entity.setPosition((Short) views.value(parameters, "p", Short.class));
    entity.setChunkId((Long) views.value(parameters, "id", Long.class));
    entity.setSourceTitle((String) views.value(parameters, "title", String.class));
    entity.setSourceUrl((String) views.value(parameters, "url", String.class));
    entity.setSourceYear((Short) views.value(parameters, "year", Short.class));
    entity.setLocator((String) views.value(parameters, "locator", String.class));
    var saved = messageCitationsJpa.saveAndFlush(entity);
    return 1;
  }

  private int applyConversationsForSave(Map<String, ?> parameters) {
    var conversation =
        conversationsJpa.findById((UUID) parameters.get("id")).orElseThrow(ApiException::missing);
    conversation.setUpdatedAt(Instant.now());
    if (conversation.getDisplayTitle() == null)
      conversation.setDisplayTitle((String) parameters.get("title"));
    return 1;
  }
}
