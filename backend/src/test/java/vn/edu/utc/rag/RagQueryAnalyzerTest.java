package vn.edu.utc.rag;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import vn.edu.utc.rag.service.chat.RagQueryAnalyzer;

class RagQueryAnalyzerTest {

  private final RagQueryAnalyzer analyzer = new RagQueryAnalyzer();

  @Test
  void extractsExactProgramMethodCampusAndYearMetadata() {
    var plan =
        analyzer.analyze(
            "Chỉ tiêu ngành 7480201 xét theo PT3 (HSA) tổ hợp X06 năm 2026 tại cơ sở Hà Nội (GHA)?",
            List.of());

    assertThat(plan.exactCode1()).isEqualTo("7480201");
    assertThat(plan.exactCode2()).isEqualTo("PT3");
    assertThat(plan.campusHint()).isEqualTo("GHA");
    assertThat(plan.yearHint()).isEqualTo(2026);
    assertThat(plan.expandedWithHistory()).isFalse();
    assertThat(plan.lexicalQuery()).contains("7480201").contains("pt3").contains(" OR ");
  }

  @Test
  void detectsHighQualityProgramCodeAndHcmCampus() {
    var plan =
        analyzer.analyze(
            "Ngành 7520130 QT ở Phân hiệu TP.HCM (GSA) xét tổ hợp nào?", List.of());

    assertThat(plan.exactCode1()).isEqualTo("7520130 QT");
    assertThat(plan.campusHint()).isEqualTo("GSA");
  }

  @Test
  void doesNotBiasCampusWhenComparingBothCampuses() {
    var plan =
        analyzer.analyze(
            "So sánh điểm chuẩn giữa cơ sở Hà Nội (GHA) và Phân hiệu TP.HCM (GSA)?", List.of());

    assertThat(plan.campusHint()).isEmpty();
  }

  @Test
  void expandsAnaphoricFollowUpUsingPreviousUserTurn() {
    List<Map<String, Object>> history =
        List.of(
            Map.of(
                "author_type",
                "USER",
                "body",
                "Ngành Công nghệ thông tin 7480201 cơ sở Hà Nội năm 2026 lấy bao nhiêu chỉ tiêu?"),
            Map.of(
                "author_type",
                "ASSISTANT",
                "body",
                "Ngành Công nghệ thông tin (7480201) lấy 180 chỉ tiêu."));

    var plan = analyzer.analyze("Còn học phí và tổ hợp xét tuyển ngành đó thì sao?", history);

    assertThat(plan.expandedWithHistory()).isTrue();
    assertThat(plan.embeddingQuery()).contains("7480201").contains("học phí");
    assertThat(plan.exactCode1()).isEqualTo("7480201");
    assertThat(plan.campusHint()).isEqualTo("GHA");
    assertThat(plan.yearHint()).isEqualTo(2026);
  }

  @Test
  void formatsAndTruncatesChatHistoryRoles() {
    String longBody = "A".repeat(700);
    var formatted =
        analyzer.formatHistoryForChat(
            List.of(
                Map.of("author_type", "USER", "body", "Câu hỏi đầu"),
                Map.of("author_type", "ASSISTANT", "body", longBody)));

    assertThat(formatted).hasSize(2);
    assertThat(formatted.get(0)).containsEntry("role", "user").containsEntry("content", "Câu hỏi đầu");
    assertThat(formatted.get(1).get("role")).isEqualTo("assistant");
    assertThat(formatted.get(1).get("content")).hasSize(601).endsWith("…");
  }

  @Test
  void preservesProgramCodeAndYearAcrossInterleavedThanksTurn() {
    List<Map<String, Object>> history =
        List.of(
            Map.of("author_type", "USER", "body", "Chỉ tiêu ngành 7480201 năm 2026?"),
            Map.of(
                "author_type",
                "ASSISTANT",
                "body",
                "Theo thông báo tuyển sinh 2026, ngành 7480201 có chỉ tiêu 180."),
            Map.of("author_type", "USER", "body", "Cảm ơn bạn!"),
            Map.of(
                "author_type",
                "ASSISTANT",
                "body",
                "Không có gì đâu! Nếu bạn còn thắc mắc nào khác về tuyển sinh UTC, cứ hỏi mình nhé."));

    var plan = analyzer.analyze("Thế học phí thì sao?", history);

    assertThat(plan.expandedWithHistory()).isTrue();
    assertThat(plan.exactCode1()).isEqualTo("7480201");
    assertThat(plan.yearHint()).isEqualTo(2026);
    assertThat(plan.embeddingQuery()).contains("7480201").contains("2026").contains("học phí");
    assertThat(plan.embeddingQuery()).doesNotContain("Cảm ơn");

    var formatted = analyzer.formatHistoryForChat(history);
    assertThat(formatted).hasSize(2);
    assertThat(formatted.get(0).get("content")).isEqualTo("Chỉ tiêu ngành 7480201 năm 2026?");
    assertThat(formatted.get(1).get("content")).contains("180");
  }

  @Test
  void filtersConversationalExchangesAndCapsContextWindowToSixMessages() {
    List<Map<String, Object>> history =
        List.of(
            Map.of("author_type", "USER", "body", "Xin chào!"),
            Map.of("author_type", "ASSISTANT", "body", "Xin chào! Mình là trợ lý tuyển sinh UTC."),
            Map.of("author_type", "USER", "body", "Ngành 7520130 ở cơ sở Hà Nội (GHA) có tổ hợp nào?"),
            Map.of("author_type", "ASSISTANT", "body", "Ngành 7520130 xét A00, A01."),
            Map.of("author_type", "USER", "body", "Còn điểm chuẩn ngành đó năm 2025?"),
            Map.of("author_type", "ASSISTANT", "body", "Điểm chuẩn năm 2025 là 24.5."),
            Map.of("author_type", "USER", "body", "Cảm ơn ad nha 🙏"),
            Map.of("author_type", "ASSISTANT", "body", "Không có gì đâu!"),
            Map.of("author_type", "USER", "body", "Chỉ tiêu ngành 7480201 ở Phân hiệu TP.HCM (GSA) năm 2026?"),
            Map.of("author_type", "ASSISTANT", "body", "Chỉ tiêu tại GSA là 120."),
            Map.of("author_type", "USER", "body", "Còn phương thức xét tuyển PT3 thì sao?"),
            Map.of("author_type", "ASSISTANT", "body", "PT3 xét kết quả ĐGNL/ĐGTD."),
            Map.of("author_type", "USER", "body", "Bạn làm được gì?"),
            Map.of("author_type", "ASSISTANT", "body", "Mình hỗ trợ tra cứu tuyển sinh UTC."));

    var plan = analyzer.analyze("Thế học phí thì sao?", history);
    assertThat(plan.expandedWithHistory()).isTrue();
    assertThat(plan.exactCode1()).isEqualTo("PT3");

    var formatted = analyzer.formatHistoryForChat(history);
    assertThat(formatted).hasSize(6);
    assertThat(formatted)
        .extracting(m -> m.get("content"))
        .noneMatch(s -> s.contains("Xin chào") || s.contains("Cảm ơn") || s.contains("Bạn làm được gì"));
  }
}
