package vn.edu.utc.rag.service.chat;

import org.springframework.stereotype.Component;

/**
 * Provides natural, concise Vietnamese responses for purely conversational intents without calling
 * Ollama or fabricating admissions facts.
 */
@Component
public class ConversationResponseProvider {

  public String replyFor(ConversationIntent intent) {
    if (intent == null || !intent.isConversational()) {
      throw new IllegalArgumentException(
          "Conversational response requested for non-conversational intent: " + intent);
    }
    return switch (intent) {
      case GREETING ->
          "Xin chào! Mình là trợ lý tư vấn tuyển sinh của Trường Đại học Giao thông vận tải (UTC)."
              + " Bạn cần tìm hiểu thông tin gì về ngành đào tạo, chỉ tiêu, tổ hợp xét tuyển, điểm"
              + " chuẩn hay học phí?";
      case THANKS ->
          "Không có gì đâu! Nếu bạn còn thắc mắc nào khác về tuyển sinh UTC, cứ hỏi mình bất cứ"
              + " lúc nào nhé.";
      case GOODBYE ->
          "Tạm biệt bạn! Chúc bạn có một kỳ tuyển sinh thật thuận lợi. Khi nào cần tra cứu thêm"
              + " thông tin về UTC, hãy quay lại hỏi mình nhé.";
      case BOT_IDENTITY ->
          "Mình là trợ lý ảo tư vấn tuyển sinh của Trường Đại học Giao thông vận tải (UTC). Mình"
              + " trả lời các câu hỏi tuyển sinh dựa trên các tài liệu và thông báo chính thức đã"
              + " được xác minh của nhà trường.";
      case BOT_CAPABILITIES ->
          "Mình có thể hỗ trợ bạn tra cứu thông tin tuyển sinh chính thức của Trường Đại học Giao"
              + " thông vận tải (UTC) tại cả cơ sở Hà Nội (GHA) và Phân hiệu TP.HCM (GSA), bao"
              + " gồm: ngành đào tạo và mã ngành, chỉ tiêu, phương thức và tổ hợp xét tuyển, điểm"
              + " chuẩn, học phí và hướng dẫn tuyển sinh. Bạn muốn tìm hiểu nội dung nào?";
      case KNOWLEDGE_QUERY ->
          throw new IllegalArgumentException("No canned reply for KNOWLEDGE_QUERY.");
    };
  }
}

