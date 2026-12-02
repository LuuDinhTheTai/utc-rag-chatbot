package vn.edu.utc.rag.dto.request.editorial;

import com.fasterxml.jackson.annotation.JsonSetter;
import java.util.List;
import java.util.Map;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class EditorialDraftRequest extends RequestBody {
  @JsonSetter("source_revision_id")
  public void setSourceRevisionId(String value) {
    put("source_revision_id", value);
  }

  @JsonSetter("duration_months")
  public void setDurationMonths(Integer value) {
    put("duration_months", value);
  }

  @JsonSetter("total_credits")
  public void setTotalCredits(Integer value) {
    put("total_credits", value);
  }

  @JsonSetter("objectives")
  public void setObjectives(String value) {
    put("objectives", value);
  }

  @JsonSetter("learning_outcomes")
  public void setLearningOutcomes(String value) {
    put("learning_outcomes", value);
  }

  @JsonSetter("career_paths")
  public void setCareerPaths(String value) {
    put("career_paths", value);
  }

  @JsonSetter("title")
  public void setTitle(String value) {
    put("title", value);
  }

  @JsonSetter("body")
  public void setBody(String value) {
    put("body", value);
  }

  @JsonSetter("amount_vnd")
  public void setAmountVnd(String value) {
    put("amount_vnd", value);
  }

  @JsonSetter("charge_unit")
  public void setChargeUnit(String value) {
    put("charge_unit", value);
  }

  @JsonSetter("eligibility_text")
  public void setEligibilityText(String value) {
    put("eligibility_text", value);
  }

  @JsonSetter("due_at")
  public void setDueAt(String value) {
    put("due_at", value);
  }

  @JsonSetter("formula_key")
  public void setFormulaKey(String value) {
    put("formula_key", value);
  }

  @JsonSetter("formula_config")
  public void setFormulaConfig(Map<String, Object> value) {
    put("formula_config", value);
  }

  @JsonSetter("output_scale_code")
  public void setOutputScaleCode(String value) {
    put("output_scale_code", value);
  }

  @JsonSetter("methods")
  public void setMethods(List<Map<String, Object>> value) {
    put("methods", value);
  }

  @JsonSetter("choices")
  public void setChoices(List<Map<String, Object>> value) {
    put("choices", value);
  }

  @JsonSetter("schedule_events")
  public void setScheduleEvents(List<Map<String, Object>> value) {
    put("schedule_events", value);
  }

  @JsonSetter("courses")
  public void setCourses(List<Map<String, Object>> value) {
    put("courses", value);
  }

  @JsonSetter("entries")
  public void setEntries(List<Map<String, Object>> value) {
    put("entries", value);
  }

  @JsonSetter("inputs")
  public void setInputs(List<Map<String, Object>> value) {
    put("inputs", value);
  }
}
