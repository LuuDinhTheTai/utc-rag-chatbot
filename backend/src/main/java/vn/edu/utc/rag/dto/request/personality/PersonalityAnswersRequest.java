package vn.edu.utc.rag.dto.request.personality;

import com.fasterxml.jackson.annotation.JsonSetter;
import java.util.List;
import java.util.Map;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class PersonalityAnswersRequest extends RequestBody {
  @JsonSetter("answers")
  public void setAnswers(List<Map<String, Object>> value) {
    put("answers", value);
  }
}
