package vn.edu.utc.rag.service.chat;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Deterministic, whole-utterance classifier for social and bot-meta turns.
 *
 * <p>Uses strict full-string matching after Vietnamese diacritic folding and punctuation/emoji
 * normalization. Any message that combines a greeting or thanks with an admissions question, or any
 * ambiguous input, falls back to {@link ConversationIntent#KNOWLEDGE_QUERY}.
 */
@Component
public class ConversationIntentClassifier {

  private static final int MAX_CONVERSATIONAL_LENGTH = 160;

  private static final Pattern NON_ALNUM = Pattern.compile("[^\\p{L}\\p{Nd}]+");

  private static final String CALLER = "(?:(?:em|minh|toi|cho em|cho minh|cho toi)\\s+)?";

  private static final String VOCATIVE =
      "(?:\\s+(?:ban|bot|chatbot|ad|admin|ai|tro ly(?:\\s+ao)?(?:\\s+utc)?|em|anh|chi|thay|co"
          + "|cac ban|moi nguoi|utc|utc2|truong utc|nha truong|there|assistant|friend|everyone|guys))?";

  private static final String POLITE_TAIL =
      "(?:\\s+(?:oi|a|ah|ak|nha|nhe|nhen|ha|hen|voi|di|nhe ban|nha ban|ban nhe|ban nha|ban a"
          + "|ad nhe|ad nha|ad a|bot nhe|bot nha|bot a))?";

  private static final String QUESTION_TAIL =
      "(?:\\s+(?:vay|the|nhi|a|ah|ak|nha|nhe|nhen|ha|hen|vay a|the a|nhi a|ban|bot|ad))?";

  private static final String GREETING_PREFIX =
      "(?:(?:xin\\s+)?chao|hi+|he+y+|he+llo+|helo|alo|a lo)"
          + "(?:\\s+(?:ban|bot|chatbot|ad|admin|tro ly(?:\\s+ao)?|em|anh|chi|utc|there))?"
          + "(?:\\s+(?:oi|a|nha|nhe))?\\s+";

  private static final Pattern GREETING_PATTERN =
      Pattern.compile(
          "^("
              + CALLER
              + "(?:xin\\s+)?chao"
              + "(?:\\s+(?:buoi\\s+(?:sang|trua|chieu|toi)|ngay\\s+moi|ca\\s+nha))?"
              + VOCATIVE
              + POLITE_TAIL
              + "|(?:hi+|he+y+|he+llo+|helo|yo|hola|greetings"
              + "|good\\s+(?:morning|afternoon|evening))"
              + VOCATIVE
              + POLITE_TAIL
              + "|(?:a\\s*lo+)"
              + VOCATIVE
              + POLITE_TAIL
              + "|(?:ban|ad|admin|bot|chatbot|tro ly(?:\\s+ao)?)\\s+oi"
              + "(?:\\s+(?:a|nha|nhe))?"
              + "|co\\s+ai\\s+(?:o\\s+day\\s+)?khong"
              + POLITE_TAIL
              + ")$");

  private static final Pattern THANKS_PATTERN =
      Pattern.compile(
          "^("
              + "(?:(?:da|vang|ok+|oke+|okay|uh|u|roi|hay qua|tuyet voi|tot qua)\\s+)?"
              + "(?:(?:em|minh|toi|xin)\\s+)?"
              + "cam\\s+on"
              + "(?:\\s+(?:ban|bot|chatbot|ad|admin|tro ly(?:\\s+ao)?|em|anh|chi|thay|co|utc|truong))?"
              + "(?:\\s+(?:rat\\s+nhieu|nhieu|lam|qua|thong tin|cau tra loi"
              + "|da\\s+(?:ho tro|giup|giup do|tra loi|tu van|chia se)"
              + "|rat\\s+huu\\s+ich|huu\\s+ich))?"
              + "(?:\\s+(?:rat\\s+nhieu|nhieu|lam|qua))?"
              + POLITE_TAIL
              + "|(?:(?:ok+|oke+|okay)\\s+)?(?:thanks(?:\\s+a\\s+lot)?|thank\\s+you(?:\\s+(?:so|very)\\s+much)?"
              + "|many\\s+thanks|thx+|tks+|tkss|ty|tysm|appreciate\\s+it|much\\s+appreciated)"
              + VOCATIVE
              + POLITE_TAIL
              + ")$");

  private static final Pattern GOODBYE_PATTERN =
      Pattern.compile(
          "^("
              + "(?:(?:da|vang|ok+|oke+|okay|thoi|cam on(?:\\s+ban)?)\\s+)?"
              + "(?:(?:em|minh|toi|xin|chao)\\s+)?"
              + "(?:tam\\s+biet(?:\\s+hen\\s+gap\\s+lai)?|bai(?:\\s+bai)?|pai|pp"
              + "|hen\\s+gap\\s+lai(?:\\s+(?:sau|nhe|nha))?"
              + "|chuc\\s+(?:ngu\\s+ngon|mot\\s+ngay\\s+tot\\s+lanh|ngay\\s+tot\\s+lanh)"
              + "|ngu\\s+ngon"
              + "|bye+|bye\\s*bye|good\\s*bye|see\\s+(?:you|ya)(?:\\s+(?:later|soon))?"
              + "|cya|good\\s*night|farewell|take\\s+care)"
              + VOCATIVE
              + POLITE_TAIL
              + ")$");

  private static final Pattern BOT_IDENTITY_PATTERN =
      Pattern.compile(
          "^(?:"
              + GREETING_PREFIX
              + ")?("
              + "(?:ban|cau|may|bot|chatbot|tro ly(?:\\s+ao)?|he thong)\\s+"
              + "(?:la\\s+(?:ai|gi|bot|chatbot|tro\\s+ly\\s+(?:gi|nao)"
              + "|nguoi\\s+hay\\s+(?:bot|ai|may)|(?:bot|ai|may)\\s+hay\\s+nguoi)"
              + "|ten\\s+(?:la\\s+)?gi"
              + "|co\\s+phai\\s+(?:ai|bot|chatbot|tro\\s+ly(?:\\s+ao)?|nguoi(?:\\s+that)?)\\s+khong)"
              + QUESTION_TAIL
              + "|(?:ten(?:\\s+cua)?\\s+(?:ban|bot|chatbot)\\s+la\\s+gi)"
              + QUESTION_TAIL
              + "|(?:day\\s+la\\s+(?:ai|bot\\s+gi|chatbot\\s+gi|tro\\s+ly\\s+gi))"
              + QUESTION_TAIL
              + "|(?:ai\\s+dang\\s+tra\\s+loi(?:\\s+(?:toi|minh|em))?)"
              + QUESTION_TAIL
              + "|(?:(?:hay\\s+)?gioi\\s+thieu\\s+(?:ve\\s+ban|ban\\s+than)(?:\\s+(?:di|nhe|nha))?)"
              + "|(?:who\\s+are\\s+you|what\\s+are\\s+you|what\\s*(?:is|s)\\s+your\\s+name"
              + "|introduce\\s+yourself|tell\\s+me\\s+about\\s+yourself"
              + "|are\\s+you\\s+(?:a\\s+)?(?:bot|chatbot|ai|human|real))"
              + ")$");

  private static final Pattern BOT_CAPABILITIES_PATTERN =
      Pattern.compile(
          "^(?:"
              + GREETING_PREFIX
              + ")?("
              + "(?:ban|bot|chatbot|chatbot\\s+nay|tro\\s+ly(?:\\s+ao)?|he\\s+thong)\\s+"
              + "(?:(?:co\\s+the\\s+)?(?:lam\\s+(?:duoc\\s+)?(?:nhung\\s+)?gi"
              + "|giup\\s+(?:duoc\\s+)?(?:nhung\\s+)?gi(?:\\s+cho\\s+(?:toi|minh|em))?"
              + "|giup\\s+(?:toi|minh|em)\\s+(?:duoc\\s+)?(?:nhung\\s+)?gi"
              + "|ho\\s+tro\\s+(?:duoc\\s+)?(?:nhung\\s+)?gi(?:\\s+cho\\s+(?:toi|minh|em))?"
              + "|tra\\s+loi\\s+(?:duoc\\s+)?(?:nhung\\s+)?gi"
              + "|tu\\s+van\\s+(?:duoc\\s+)?(?:nhung\\s+)?gi"
              + "|biet\\s+(?:duoc\\s+)?(?:nhung\\s+)?gi)"
              + "|co\\s+(?:nhung\\s+)?chuc\\s+nang\\s+(?:gi|nao)"
              + "|dung\\s+de\\s+lam\\s+gi)"
              + QUESTION_TAIL
              + "|(?:chuc\\s+nang(?:\\s+cua)?\\s+(?:ban|bot|chatbot)\\s+la\\s+gi)"
              + QUESTION_TAIL
              + "|(?:(?:toi|minh|em)\\s+)?(?:co\\s+the\\s+)?hoi\\s+(?:ban\\s+)?(?:duoc\\s+)?(?:nhung\\s+)?gi"
              + QUESTION_TAIL
              + "|(?:(?:cach\\s+|huong\\s+dan\\s+)?(?:su\\s+dung|dung)\\s+(?:ban|bot|chatbot)(?:\\s+nhu\\s+the\\s+nao)?)"
              + QUESTION_TAIL
              + "|(?:what\\s+can\\s+you\\s+do|what\\s+do\\s+you\\s+do"
              + "|how\\s+can\\s+you\\s+help(?:\\s+me)?|what\\s+are\\s+your\\s+capabilities"
              + "|what\\s+can\\s+i\\s+ask(?:\\s+you)?|help(?:\\s+me)?)"
              + ")$");

  public ConversationIntent classify(String rawMessage) {
    if (rawMessage == null) return ConversationIntent.KNOWLEDGE_QUERY;
    String trimmed = rawMessage.trim();
    if (trimmed.isEmpty() || trimmed.length() > MAX_CONVERSATIONAL_LENGTH) {
      return ConversationIntent.KNOWLEDGE_QUERY;
    }

    String normalized = normalize(trimmed);
    if (normalized.isEmpty()) {
      return ConversationIntent.KNOWLEDGE_QUERY;
    }

    if (BOT_IDENTITY_PATTERN.matcher(normalized).matches()) {
      return ConversationIntent.BOT_IDENTITY;
    }
    if (BOT_CAPABILITIES_PATTERN.matcher(normalized).matches()) {
      return ConversationIntent.BOT_CAPABILITIES;
    }
    if (GOODBYE_PATTERN.matcher(normalized).matches()) {
      return ConversationIntent.GOODBYE;
    }
    if (THANKS_PATTERN.matcher(normalized).matches()) {
      return ConversationIntent.THANKS;
    }
    if (GREETING_PATTERN.matcher(normalized).matches()) {
      return ConversationIntent.GREETING;
    }
    return ConversationIntent.KNOWLEDGE_QUERY;
  }

  static String normalize(String input) {
    if (input == null || input.isEmpty()) return "";
    String nfd = Normalizer.normalize(input, Normalizer.Form.NFD);
    String noMarks = nfd.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
    String folded = noMarks.replace('đ', 'd').replace('Đ', 'd').toLowerCase(Locale.ROOT);
    return NON_ALNUM.matcher(folded).replaceAll(" ").trim();
  }
}
