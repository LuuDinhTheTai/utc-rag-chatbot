package vn.edu.utc.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.edu.utc.rag.configuration.security.Access;
import vn.edu.utc.rag.configuration.security.RateLimits;
import vn.edu.utc.rag.configuration.web.pagination.PageRequestFactory;
import vn.edu.utc.rag.integration.ollama.OllamaClient;
import vn.edu.utc.rag.mapper.common.EntityMapper;
import vn.edu.utc.rag.persistence.repository.ConversationsRepository;
import vn.edu.utc.rag.persistence.repository.DocumentRevisionsRepository;
import vn.edu.utc.rag.persistence.repository.MessageCitationsRepository;
import vn.edu.utc.rag.persistence.repository.MessagesRepository;
import vn.edu.utc.rag.persistence.repository.query.ChatQueryRepository;
import vn.edu.utc.rag.service.chat.ChatPersistenceService;
import vn.edu.utc.rag.service.chat.ChatService;
import vn.edu.utc.rag.service.chat.ConversationIntentClassifier;
import vn.edu.utc.rag.service.chat.ConversationResponseProvider;
import vn.edu.utc.rag.service.chat.RagQueryAnalyzer;

class ChatServiceRoutingTest {

  @Test
  void conversationalTurnSkipsDocumentCheckRetrievalAndOllama() {
    Access access = mock(Access.class);
    PageRequestFactory pages = mock(PageRequestFactory.class);
    ChatPersistenceService store = mock(ChatPersistenceService.class);
    OllamaClient ai = mock(OllamaClient.class);
    RateLimits limits = mock(RateLimits.class);
    ConversationIntentClassifier classifier = new ConversationIntentClassifier();
    ConversationResponseProvider provider = new ConversationResponseProvider();
    RagQueryAnalyzer analyzer = new RagQueryAnalyzer(classifier);
    ChatQueryRepository repository = mock(ChatQueryRepository.class);
    EntityMapper views = mock(EntityMapper.class);
    ConversationsRepository conversationsJpa = mock(ConversationsRepository.class);
    MessageCitationsRepository citationsJpa = mock(MessageCitationsRepository.class);
    MessagesRepository messagesJpa = mock(MessagesRepository.class);
    DocumentRevisionsRepository revisionsJpa = mock(DocumentRevisionsRepository.class);
    HttpServletRequest req = mock(HttpServletRequest.class);

    ChatService service =
        new ChatService(
            access,
            pages,
            store,
            ai,
            limits,
            analyzer,
            classifier,
            provider,
            repository,
            views,
            conversationsJpa,
            citationsJpa,
            messagesJpa,
            revisionsJpa);

    UUID conversationId = UUID.randomUUID();
    UUID clientMessageId = UUID.randomUUID();
    when(access.caller(req)).thenReturn("user:test");
    when(store.replay(conversationId, clientMessageId, "Xin chào!"))
        .thenReturn(null);
    Map<String, Object> turnPayload =
        Map.of(
            "user_message", Map.of("id", clientMessageId.toString()),
            "assistant_message", Map.of("answer_status", "ANSWERED", "citations", List.of()));
    when(store.saveConversationalReply(
            eq(conversationId), eq(clientMessageId), eq("Xin chào!"), anyString(), eq(req)))
        .thenReturn(Map.of("replayed", false, "turn", turnPayload));

    var result =
        service.send(
            conversationId.toString(),
            Map.of("client_message_id", clientMessageId.toString(), "content", "Xin chào!"),
            req);

    assertThat(result.replayed()).isFalse();
    assertThat(result.turn()).isEqualTo(turnPayload);
    verify(access).own("conversations", conversationId, req);
    verify(limits).hit(eq("chat:user:test"), eq(10), eq(Duration.ofMinutes(1)));
    verify(store)
        .saveConversationalReply(
            eq(conversationId), eq(clientMessageId), eq("Xin chào!"), anyString(), eq(req));
    verify(store, never()).save(any(), any(), any(), any(), anyList(), any());
    verifyNoInteractions(revisionsJpa, repository, ai);
  }
}

