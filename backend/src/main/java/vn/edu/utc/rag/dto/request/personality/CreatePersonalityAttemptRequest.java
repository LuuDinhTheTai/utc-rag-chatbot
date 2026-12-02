package vn.edu.utc.rag.dto.request.personality;

import com.fasterxml.jackson.annotation.JsonSetter;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class CreatePersonalityAttemptRequest extends RequestBody {
  @JsonSetter("questionnaire_version_id")
  public void setQuestionnaireVersionId(String value) {
    put("questionnaire_version_id", value);
  }
}
