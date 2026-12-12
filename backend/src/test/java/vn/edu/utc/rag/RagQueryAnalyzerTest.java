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
}
