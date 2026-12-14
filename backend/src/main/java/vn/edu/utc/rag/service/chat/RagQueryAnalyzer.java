package vn.edu.utc.rag.service.chat;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Deterministic Vietnamese admissions query analyzer and zero-LLM multi-turn context expander.
 *
 * <p>Extracts exact UTC identifiers (program codes, admission codes, methods, exam codes,
 * combinations), campus hints (GHA vs GSA), and admission year, and carries forward anchor context
 * from recent user turns when a follow-up question uses ellipsis or anaphora ("ngành đó", "còn học
 * phí thì sao?").
 */
@Component
public class RagQueryAnalyzer {

  static final int MAX_CONTEXT_MESSAGES = 6;

  private final ConversationIntentClassifier intentClassifier;

  public RagQueryAnalyzer() {
    this(new ConversationIntentClassifier());
  }

  @Autowired
  public RagQueryAnalyzer(ConversationIntentClassifier intentClassifier) {
    this.intentClassifier = Objects.requireNonNull(intentClassifier, "intentClassifier");
  }

  private static final Pattern PROGRAM_CODE =
      Pattern.compile("(?iu)\\b(7\\d{6}(?:\\s+QT\\d*|\\s*-\\s*[A-ZĐ]{2,5})?)\\b");

  private static final Pattern ADMISSION_CODE =
      Pattern.compile("(?iu)\\b(G[HS]A\\d{2}(?:[A-Z0-9]{1,4})?)\\b");

  private static final Pattern METHOD_OR_EXAM_CODE =
      Pattern.compile("(?iu)\\b(PT[1-6]|HSA|TSA|ĐGNL|DGNL|ĐGTD|DGTD|IELTS)\\b");

  private static final Pattern COMBINATION_CODE =
      Pattern.compile("(?iu)\\b([ABCDVXK]\\d{2})\\b");

  private static final Pattern YEAR_PATTERN = Pattern.compile("\\b(202[0-9]|203[0-5])\\b");

  private static final Pattern FOLLOW_UP_PHRASE =
      Pattern.compile(
          "(?iu)(^\\s*(còn|thế còn|vậy còn|vậy|thế|ngoài ra|thêm|chi tiết hơn|cụ thể hơn)\\b"
              + "|\\b(ngành đó|ngành này|chương trình đó|chương trình này|phương thức đó|phương thức này"
              + "|mã đó|mã này|tổ hợp đó|trường hợp đó|ở trên|vừa nêu|cơ sở kia|phân hiệu thì sao)\\b)");

  private static final Pattern GSA_HINT =
      Pattern.compile(
          "(?iu)\\b(gsa|utc2|phân hiệu|phan hieu|tp\\.?\\s*hcm|hồ chí minh|ho chi minh|sài gòn|sai gon|cơ sở 2|co so 2|phía nam|phia nam)\\b");

  private static final Pattern GHA_HINT =
      Pattern.compile(
          "(?iu)\\b(gha|hà nội|ha noi|cơ sở chính|co so chinh|cơ sở 1|co so 1|phía bắc|phia bac|trụ sở chính|tru so chinh)\\b");

  private static final Pattern NON_ALNUM = Pattern.compile("[^\\p{L}\\p{Nd}]+");

  private static final Set<String> STOP_WORDS =
      Set.of(
          "la", "gi", "nao", "bao", "nhieu", "cua", "va", "voi", "cho", "hoi", "ve", "nhu", "the",
          "co", "khong", "duoc", "khac", "nhung", "cac", "mot", "trong", "tai", "o", "den", "tu",
          "khi", "can", "phai", "se", "da", "dang", "hay", "hoac", "ma", "thi", "sao", "em",
          "minh", "toi", "ban", "anh", "chi", "ad", "admin", "xin", "chao", "giup", "van", "biet",
          "xem", "con", "vay", "them", "cu", "nay", "do", "tren", "duoi", "ngoai", "ra", "truong",
          "utc", "dai", "hoc", "giao", "thong");

  public record RetrievalPlan(
      String embeddingQuery,
      String lexicalQuery,
      String exactCode1,
      String exactCode2,
      String campusHint,
      int yearHint,
      boolean expandedWithHistory) {}

  public RetrievalPlan analyze(String question, List<Map<String, Object>> recentMessages) {
    String trimmed = question == null ? "" : question.trim();
    List<String> priorUserQuestions = extractPriorUserQuestions(recentMessages);

    boolean followUp = isFollowUpQuestion(trimmed, priorUserQuestions);
    String anchorTurn = followUp && !priorUserQuestions.isEmpty() ? priorUserQuestions.getLast() : "";

    String embeddingQuery =
        anchorTurn.isEmpty() ? trimmed : (anchorTurn + "\nCâu hỏi tiếp theo: " + trimmed);
    if (embeddingQuery.length() > 1200) {
      embeddingQuery = embeddingQuery.substring(0, 1200);
    }

    String combinedForExtraction = anchorTurn.isEmpty() ? trimmed : (trimmed + " " + anchorTurn);
    List<String> codes = extractCodes(trimmed, anchorTurn);
    String exactCode1 = codes.size() >= 1 ? codes.get(0) : "";
    String exactCode2 = codes.size() >= 2 ? codes.get(1) : "";

    String campusHint = detectCampus(trimmed);
    if (campusHint.isEmpty() && followUp) {
      campusHint = detectCampus(anchorTurn);
    }

    int yearHint = detectYear(trimmed);
    if (yearHint == 0 && followUp) {
      yearHint = detectYear(anchorTurn);
    }

    String lexicalQuery = buildLexicalOrQuery(combinedForExtraction, codes);
    return new RetrievalPlan(
        embeddingQuery,
        lexicalQuery,
        exactCode1,
        exactCode2,
        campusHint,
        yearHint,
        !anchorTurn.isEmpty());
  }

  public List<Map<String, String>> formatHistoryForChat(List<Map<String, Object>> recentMessages) {
    List<Map<String, Object>> filtered = filterKnowledgeMessages(recentMessages);
    if (filtered.isEmpty()) return List.of();
    List<Map<String, String>> turns = new ArrayList<>();
    for (var row : filtered) {
      String author = Objects.toString(row.get("author_type"), "");
      String body = Objects.toString(row.get("body"), "").trim();
      if (body.isEmpty()) continue;
      String role = "USER".equals(author) ? "user" : ("ASSISTANT".equals(author) ? "assistant" : null);
      if (role == null) continue;
      if (body.length() > 600) body = body.substring(0, 600) + "…";
      turns.add(Map.of("role", role, "content", body));
    }
    if (turns.size() > MAX_CONTEXT_MESSAGES) {
      return new ArrayList<>(turns.subList(turns.size() - MAX_CONTEXT_MESSAGES, turns.size()));
    }
    return turns;
  }

  private List<String> extractPriorUserQuestions(List<Map<String, Object>> recentMessages) {
    List<Map<String, Object>> filtered = filterKnowledgeMessages(recentMessages);
    if (filtered.isEmpty()) return List.of();
    List<String> userTurns = new ArrayList<>();
    for (var row : filtered) {
      if ("USER".equals(row.get("author_type"))) {
        String body = Objects.toString(row.get("body"), "").trim();
        if (!body.isEmpty()) userTurns.add(body);
      }
    }
    return userTurns;
  }

  private List<Map<String, Object>> filterKnowledgeMessages(
      List<Map<String, Object>> recentMessages) {
    if (recentMessages == null || recentMessages.isEmpty()) return List.of();
    List<Map<String, Object>> filtered = new ArrayList<>();
    boolean skipNextAssistant = false;
    for (var row : recentMessages) {
      String author = Objects.toString(row.get("author_type"), "");
      String body = Objects.toString(row.get("body"), "").trim();
      if ("USER".equals(author)) {
        if (intentClassifier.classify(body).isConversational()) {
          skipNextAssistant = true;
          continue;
        }
        skipNextAssistant = false;
        filtered.add(row);
      } else if ("ASSISTANT".equals(author)) {
        if (skipNextAssistant) {
          skipNextAssistant = false;
          continue;
        }
        filtered.add(row);
      }
    }
    return filtered;
  }

  private boolean isFollowUpQuestion(String question, List<String> priorUserQuestions) {
    if (priorUserQuestions.isEmpty() || question.isEmpty()) return false;
    if (FOLLOW_UP_PHRASE.matcher(question).find()) return true;
    // Short elliptical follow-up without its own program/admission code (e.g., "học phí?", "tổ hợp nào?")
    int wordCount = question.split("\\s+").length;
    boolean hasOwnSpecificCode =
        PROGRAM_CODE.matcher(question).find() || ADMISSION_CODE.matcher(question).find();
    return wordCount <= 8 && !hasOwnSpecificCode;
  }

  private List<String> extractCodes(String current, String anchor) {
    LinkedHashSet<String> ordered = new LinkedHashSet<>();
    // Highest specificity first: program codes & admission codes, then method/exam, then combinations
    collectPattern(PROGRAM_CODE, current, ordered);
    collectPattern(ADMISSION_CODE, current, ordered);
    collectPattern(METHOD_OR_EXAM_CODE, current, ordered);
    collectPattern(COMBINATION_CODE, current, ordered);
    if (!anchor.isEmpty() && ordered.size() < 2) {
      collectPattern(PROGRAM_CODE, anchor, ordered);
      collectPattern(ADMISSION_CODE, anchor, ordered);
      collectPattern(METHOD_OR_EXAM_CODE, anchor, ordered);
    }
    return new ArrayList<>(ordered);
  }

  private void collectPattern(Pattern pattern, String input, LinkedHashSet<String> target) {
    if (input == null || input.isEmpty()) return;
    Matcher m = pattern.matcher(input);
    while (m.find()) {
      String raw = m.group(1).trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
      if (raw.equals("ĐGNL")) raw = "DGNL";
      if (raw.equals("ĐGTD")) raw = "DGTD";
      target.add(raw);
    }
  }

  private String detectCampus(String text) {
    if (text == null || text.isEmpty()) return "";
    boolean hasGsa = GSA_HINT.matcher(text).find();
    boolean hasGha = GHA_HINT.matcher(text).find();
    // If both campuses are explicitly compared, do not bias toward one side.
    if (hasGsa && hasGha) return "";
    if (hasGsa) return "GSA";
    if (hasGha) return "GHA";
    return "";
  }

  private int detectYear(String text) {
    if (text == null || text.isEmpty()) return 0;
    Matcher m = YEAR_PATTERN.matcher(text);
    int latest = 0;
    while (m.find()) {
      int y = Integer.parseInt(m.group(1));
      if (y > latest) latest = y;
    }
    return latest;
  }

  private String buildLexicalOrQuery(String text, List<String> codes) {
    LinkedHashSet<String> tokens = new LinkedHashSet<>();
    for (String code : codes) {
      for (String part : NON_ALNUM.split(foldVietnamese(code))) {
        if (part.length() >= 2) tokens.add(part);
      }
    }
    String folded = foldVietnamese(text);
    for (String raw : NON_ALNUM.split(folded)) {
      if (raw.length() < 2 || STOP_WORDS.contains(raw)) continue;
      tokens.add(raw);
      if (tokens.size() >= 14) break;
    }
    if (tokens.isEmpty()) return "";
    return String.join(" OR ", tokens);
  }

  static String foldVietnamese(String input) {
    if (input == null || input.isEmpty()) return "";
    String normalized = Normalizer.normalize(input, Normalizer.Form.NFD);
    String stripped = normalized.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
    return stripped.replace('đ', 'd').replace('Đ', 'd').toLowerCase(Locale.ROOT);
  }
}
