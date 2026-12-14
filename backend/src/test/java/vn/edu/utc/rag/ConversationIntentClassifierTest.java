package vn.edu.utc.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.edu.utc.rag.service.chat.ConversationIntent;
import vn.edu.utc.rag.service.chat.ConversationIntentClassifier;
import vn.edu.utc.rag.service.chat.ConversationResponseProvider;

class ConversationIntentClassifierTest {

  private final ConversationIntentClassifier classifier = new ConversationIntentClassifier();
  private final ConversationResponseProvider provider = new ConversationResponseProvider();

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Xin chào",
        "xin chao!!!",
        "Chào bạn 👋",
        "  chao ad nha  ",
        "Chào buổi sáng nhé!",
        "Em chào thầy ạ",
        "Hi",
        "Hello bot!",
        "Hey there 😊",
        "Good morning",
        "Alo",
        "Bạn ơi?",
        "Ad ơi!",
        "Có ai ở đây không?"
      })
  void classifiesGreetings(String input) {
    assertThat(classifier.classify(input)).isEqualTo(ConversationIntent.GREETING);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Cảm ơn",
        "Cảm ơn bạn!",
        "cam on ban nhieu nha 🙏",
        "Em cảm ơn ạ",
        "Cảm ơn bạn đã tư vấn",
        "Ok cảm ơn ad nhé",
        "Thanks",
        "Thank you so much!",
        "thx bot",
        "tks",
        "tysm"
      })
  void classifiesThanks(String input) {
    assertThat(classifier.classify(input)).isEqualTo(ConversationIntent.THANKS);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Tạm biệt",
        "tạm biệt bạn nhé 👋",
        "tam biet hen gap lai",
        "Hẹn gặp lại sau nha",
        "Chúc ngủ ngon",
        "Bye",
        "Bye bye!",
        "Goodbye",
        "See you later",
        "Good night"
      })
  void classifiesGoodbyes(String input) {
    assertThat(classifier.classify(input)).isEqualTo(ConversationIntent.GOODBYE);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Bạn là ai?",
        "ban la ai vay",
        "Bạn là gì thế?",
        "Bạn tên là gì?",
        "Tên của bạn là gì vậy?",
        "Bạn có phải bot không?",
        "Bạn là người hay AI?",
        "Xin chào, bạn là ai?",
        "Giới thiệu về bạn đi",
        "Who are you?",
        "What's your name?",
        "Are you a bot?"
      })
  void classifiesBotIdentity(String input) {
    assertThat(classifier.classify(input)).isEqualTo(ConversationIntent.BOT_IDENTITY);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Bạn làm được gì?",
        "ban co the lam duoc gi vay?",
        "Bạn có thể giúp gì cho mình?",
        "Bạn hỗ trợ những gì thế?",
        "Chatbot này làm được gì?",
        "Chức năng của bạn là gì?",
        "Mình có thể hỏi những gì?",
        "Hướng dẫn sử dụng chatbot",
        "Xin chào, bạn có thể giúp gì?",
        "What can you do?",
        "How can you help me?",
        "Help"
      })
  void classifiesBotCapabilities(String input) {
    assertThat(classifier.classify(input)).isEqualTo(ConversationIntent.BOT_CAPABILITIES);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        // Mixed greeting / thanks / goodbye / identity with admissions questions
        "Xin chào, chỉ tiêu ngành 7480201 năm 2026?",
        "Chào bạn, học phí UTC bao nhiêu?",
        "Hi bot, cho mình hỏi điểm chuẩn ngành CNTT",
        "Ad ơi cho em hỏi tổ hợp môn ngành 7480201",
        "Hello, what is the tuition fee at UTC?",
        "Cảm ơn bạn, thế còn học phí thì sao?",
        "Cảm ơn, cho hỏi thêm về cơ sở TP.HCM",
        "Thanks, what about campus GSA?",
        "Tạm biệt, trước khi đi cho hỏi điểm chuẩn 2025?",
        "Bạn là ai và trường UTC có những ngành nào?",
        // Domain questions that superficially resemble identity/capabilities
        "Hiệu trưởng trường UTC là ai?",
        "Trường Đại học Giao thông vận tải là trường gì?",
        "Hướng dẫn nhập học UTC 2026",
        "Hướng dẫn nộp hồ sơ xét tuyển PT3",
        "Help me check cutoff score 7480201",
        // Short / elliptical follow-ups / out-of-scope / ambiguous inputs
        "Chỉ tiêu ngành 7480201 năm 2026?",
        "Thế học phí thì sao?",
        "7480201",
        "Học phí?",
        "Ok",
        "Thời tiết hôm nay thế nào?",
        "👋",
        "   ",
        ""
      })
  void routesKnowledgeMixedAndAmbiguousInputsToKnowledgeQuery(String input) {
    assertThat(classifier.classify(input)).isEqualTo(ConversationIntent.KNOWLEDGE_QUERY);
  }

  @Test
  void routesNullAndOverlongMessagesToKnowledgeQuery() {
    assertThat(classifier.classify(null)).isEqualTo(ConversationIntent.KNOWLEDGE_QUERY);
    assertThat(classifier.classify("Xin chào ".repeat(25)))
        .isEqualTo(ConversationIntent.KNOWLEDGE_QUERY);
  }

  @Test
  void responseProviderHandlesAllConversationalIntentsAndRejectsKnowledgeQuery() {
    for (ConversationIntent intent : ConversationIntent.values()) {
      if (intent.isConversational()) {
        assertThat(provider.replyFor(intent)).isNotBlank();
      } else {
        assertThatThrownBy(() -> provider.replyFor(intent))
            .isInstanceOf(IllegalArgumentException.class);
      }
    }
    assertThatThrownBy(() -> provider.replyFor(null)).isInstanceOf(IllegalArgumentException.class);
  }
}

