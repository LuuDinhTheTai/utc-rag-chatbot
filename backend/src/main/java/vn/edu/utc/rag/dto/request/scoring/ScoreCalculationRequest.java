package vn.edu.utc.rag.dto.request.scoring;

import com.fasterxml.jackson.annotation.JsonSetter;
import java.util.List;
import java.util.Map;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class ScoreCalculationRequest extends RequestBody {
  @JsonSetter("rule_version_id")
  public void setRuleVersionId(String value) {
    put("rule_version_id", value);
  }

  @JsonSetter("admission_option_id")
  public void setAdmissionOptionId(String value) {
    put("admission_option_id", value);
  }

  @JsonSetter("combination_code")
  public void setCombinationCode(String value) {
    put("combination_code", value);
  }

  @JsonSetter("compare_previous_year")
  public void setComparePreviousYear(Boolean value) {
    put("compare_previous_year", value);
  }

  @JsonSetter("inputs")
  public void setInputs(List<Map<String, Object>> value) {
    put("inputs", value);
  }
}
