package vn.edu.utc.rag.service.chat;

import jakarta.servlet.http.HttpServletRequest;
import java.time.*;
import java.time.Instant;
import java.util.*;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.utc.rag.configuration.security.Access;
import vn.edu.utc.rag.configuration.security.RateLimits;
import vn.edu.utc.rag.configuration.validation.Input;
import vn.edu.utc.rag.configuration.web.pagination.PageRequestFactory;
import vn.edu.utc.rag.dto.response.chat.ChatTurnResult;
import vn.edu.utc.rag.exception.ApiException;
import vn.edu.utc.rag.integration.ollama.OllamaClient;
import vn.edu.utc.rag.mapper.common.EntityMapper;
import vn.edu.utc.rag.persistence.entity.ConversationsEntity;
import vn.edu.utc.rag.persistence.repository.ConversationsRepository;
import vn.edu.utc.rag.persistence.repository.DocumentRevisionsRepository;
import vn.edu.utc.rag.persistence.repository.MessageCitationsRepository;
import vn.edu.utc.rag.persistence.repository.MessagesRepository;
import vn.edu.utc.rag.persistence.repository.query.ChatQueryRepository;

@Service
public class ChatService {

  private static final int RECENT_HISTORY_FETCH_LIMIT = 20;

  private final Access access;

  private final PageRequestFactory pages;

  private final ChatPersistenceService store;

  private final OllamaClient ai;

  private final RateLimits limits;

  private final RagQueryAnalyzer analyzer;

  private final ConversationIntentClassifier intentClassifier;

  private final ConversationResponseProvider responseProvider;

  public ChatService(
      Access access,
      PageRequestFactory pages,
      ChatPersistenceService store,
      OllamaClient ai,
      RateLimits limits,
      RagQueryAnalyzer analyzer,
      ConversationIntentClassifier intentClassifier,
      ConversationResponseProvider responseProvider,
      ChatQueryRepository repository,
      EntityMapper views,
      ConversationsRepository conversationsJpa,
      MessageCitationsRepository messageCitationsJpa,
      MessagesRepository messagesJpa,
      DocumentRevisionsRepository documentRevisionsJpa) {
    this.access = access;
    this.pages = pages;
    this.store = store;
    this.ai = ai;
    this.limits = limits;
    this.analyzer = analyzer;
    this.intentClassifier = intentClassifier;
    this.responseProvider = responseProvider;
    this.repository = repository;
    this.views = views;
    this.conversationsJpa = conversationsJpa;
    this.messageCitationsJpa = messageCitationsJpa;
    this.messagesJpa = messagesJpa;
    this.documentRevisionsJpa = documentRevisionsJpa;
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> b, HttpServletRequest req) {
    Input.only(b, "display_title");
    UUID user = access.user(req);
    var guest = access.guest(req, false);
    if (user == null && guest == null)
      throw new ApiException(401, "UNAUTHENTICATED", "Initialize a guest session first.");
    var args = new HashMap<String, Object>();
    args.put("u", user);
    args.put("g", user == null ? guest.hash() : null);
    args.put(
        "expiry", user == null ? OffsetDateTime.ofInstant(guest.expires(), ZoneOffset.UTC) : null);
    args.put("title", b.containsKey("display_title") ? Input.text(b, "display_title") : null);
    var row = findConversationsForCreate(args);
    return row;
  }

  public Object history(HttpServletRequest req) {
    UUID u = access.requireUser(req);
    return repository.findPageForHistory(Map.of("u", u), pages.request(req));
  }

  public Object conversation(String id, HttpServletRequest req) {
    var r = access.own("conversations", Input.uuid(id), req);
    r.remove("owner_user_id");
    r.remove("guest_token_hash");
    return r;
  }

  @Transactional
  public void delete(String id, HttpServletRequest req) {
    UUID c = Input.uuid(id);
    findConversationsForDelete(Map.of("id", c));
    access.own("conversations", c, req);
    applyMessageCitationsForDelete(Map.of("id", c));
    applyMessagesForDelete(Map.of("id", c));
    applyConversationsForDelete(Map.of("id", c));
  }

  public Object messages(String id, HttpServletRequest req) {
    UUID c = Input.uuid(id);
    access.own("conversations", c, req);
    var result = repository.findPageForMessages(Map.of("id", c), pages.request(req));
    @SuppressWarnings("unchecked")
    var data = (List<Map<String, Object>>) result.get("data");
    return Map.of(
        "data",
        data.stream().map(m -> store.message(c, UUID.fromString(m.get("id").toString()))).toList(),
        "pagination",
        result.get("pagination"));
  }

  public Object message(String id, String message, HttpServletRequest req) {
    UUID c = Input.uuid(id);
    access.own("conversations", c, req);
    return store.message(c, Input.uuid(message));
  }

  public ChatTurnResult send(String id, Map<String, Object> b, HttpServletRequest req) {
    UUID c = Input.uuid(id);
    access.own("conversations", c, req);
    Input.only(b, "client_message_id", "content");
    UUID client = Input.uuid(Input.text(b, "client_message_id"));
    String question = Input.text(b, "content");
    if (question.length() > 4000) throw ApiException.invalid("Question is too long.");
    var replay = store.replay(c, client, question);
    if (replay != null) return new ChatTurnResult(replay, true);
    limits.hit("chat:" + access.caller(req), 10, Duration.ofMinutes(1));
    ConversationIntent intent = intentClassifier.classify(question);
    if (intent.isConversational()) {
      String answer = responseProvider.replyFor(intent);
      var result = store.saveConversationalReply(c, client, question, answer, req);
      return new ChatTurnResult(result.get("turn"), Boolean.TRUE.equals(result.get("replayed")));
    }
    var available = findDocumentRevisionsForSend(Map.of());
    List<Map<String, Object>> recentMessages =
        repository.findRecentMessagesForSend(c, RECENT_HISTORY_FETCH_LIMIT);
    List<Map<String, Object>> chunks = List.of();
    if (Long.parseLong(available.get("n").toString()) > 0) {
      var plan = analyzer.analyze(question, recentMessages);
      String embedding = ai.embed(plan.embeddingQuery());
      chunks =
          repository.findHybridDocumentChunksForSend(
              Map.of(
                  "v", embedding,
                  "lex", plan.lexicalQuery(),
                  "code1", plan.exactCode1(),
                  "code2", plan.exactCode2(),
                  "campus", plan.campusHint(),
                  "year", plan.yearHint()));
    }
    String context = formatContext(chunks);
    List<Map<String, String>> chatHistory = analyzer.formatHistoryForChat(recentMessages);
    String answer;
    if (chunks.isEmpty()) {
      answer =
          "Hiện chưa có đủ nguồn UTC đã xác minh để trả lời câu hỏi này. Bạn vui lòng xem thông"
              + " báo chính thức hoặc liên hệ bộ phận tuyển sinh.";
    } else if (chatHistory.isEmpty()) {
      answer = ai.answer(question, context);
    } else {
      answer = ai.answer(question, context, chatHistory);
    }
    var result = store.save(c, client, question, answer, chunks, req);
    return new ChatTurnResult(result.get("turn"), Boolean.TRUE.equals(result.get("replayed")));
  }

  private String formatContext(List<Map<String, Object>> chunks) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < chunks.size(); i++) {
      var m = chunks.get(i);
      if (i > 0) sb.append("\n\n");
      String locator = Objects.toString(m.get("locator"), "").trim();
      sb.append(
          """
          [Nguồn %d]
          Tên tài liệu: %s
          Vị trí: %s
          URL nguồn: %s
          Năm tuyển sinh: %s
          Cơ sở: %s
          Trích đoạn:
          %s
          """
              .formatted(
                  i + 1,
                  Objects.toString(m.get("title"), "Tài liệu UTC"),
                  locator.isEmpty() ? "Chưa xác định" : locator,
                  Objects.toString(m.get("official_url"), "Chưa xác định"),
                  Objects.toString(m.get("admission_year"), "Chưa xác định"),
                  Objects.toString(m.get("campus_code"), "Chưa xác định"),
                  Objects.toString(m.get("body"), "")));
    }
    return sb.toString();
  }

  @Transactional
  public void feedback(String id, String message, Map<String, Object> b, HttpServletRequest req) {
    UUID c = Input.uuid(id), m = Input.uuid(message);
    access.own("conversations", c, req);
    Input.only(b, "is_helpful", "comment_text");
    if (!(b.get("is_helpful") instanceof Boolean))
      throw ApiException.invalid("is_helpful is required.");
    findMessagesForFeedback(Map.of("id", m, "c", c));
    var args = new HashMap<String, Object>();
    args.put("id", m);
    args.put("helpful", b.get("is_helpful"));
    args.put("comment", b.get("comment_text") == null ? null : Input.text(b, "comment_text"));
    repository.applyChatFeedbackEntriesForFeedback(args);
  }

  private final ChatQueryRepository repository;

  private Map<String, Object> findConversationsForCreate(Map<String, ?> parameters) {
    var entity = new ConversationsEntity();
    entity.setOwnerUserId((UUID) views.value(parameters, "u", UUID.class));
    entity.setGuestTokenHash((String) views.value(parameters, "g", String.class));
    entity.setDisplayTitle((String) views.value(parameters, "title", String.class));
    entity.setExpiresAt((Instant) views.value(parameters, "expiry", Instant.class));
    entity.setCreatedAt(Instant.now());
    entity.setUpdatedAt(Instant.now());
    var saved = conversationsJpa.saveAndFlush(entity);
    return views.project(saved, "id,display_title,expires_at,created_at,updated_at");
  }

  private final EntityMapper views;

  private final ConversationsRepository conversationsJpa;

  private Map<String, Object> findConversationsForDelete(Map<String, ?> parameters) {
    var result = conversationsJpa.findLockedById((UUID) views.value(parameters, "id", UUID.class));
    return result.map(e -> views.project(e, "id")).orElseThrow(ApiException::missing);
  }

  private int applyMessageCitationsForDelete(Map<String, ?> parameters) {
    return messageCitationsJpa.deleteByConversation((UUID) parameters.get("id"));
  }

  private final MessageCitationsRepository messageCitationsJpa;

  private int applyMessagesForDelete(Map<String, ?> parameters) {
    {
      int count =
          messagesJpa.deleteByConversationId((UUID) views.value(parameters, "id", UUID.class));
      messagesJpa.flush();
      return count;
    }
  }

  private final MessagesRepository messagesJpa;

  private int applyConversationsForDelete(Map<String, ?> parameters) {
    {
      conversationsJpa.deleteById((UUID) views.value(parameters, "id", UUID.class));
      conversationsJpa.flush();
      return 1;
    }
  }

  private Map<String, Object> findDocumentRevisionsForSend(Map<String, ?> parameters) {
    var result =
        documentRevisionsJpa.countByStatusAndSourceVerifiedTrueAndRevokedAtIsNull("PUBLISHED");
    return Map.of("n", result.toString());
  }

  private final DocumentRevisionsRepository documentRevisionsJpa;

  private Map<String, Object> findMessagesForFeedback(Map<String, ?> parameters) {
    var result =
        messagesJpa.findByIdAndConversationIdAndAuthorType(
            (UUID) views.value(parameters, "id", UUID.class),
            (UUID) views.value(parameters, "c", UUID.class),
            "ASSISTANT");
    return result.map(e -> views.project(e, "id")).orElseThrow(ApiException::missing);
  }
}
