package vn.edu.utc.rag.dto.request.editorial;

import com.fasterxml.jackson.annotation.JsonSetter;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class CreateEditorialItemRequest extends RequestBody {
  @JsonSetter("campus_code")
  public void setCampusCode(String value) {
    put("campus_code", value);
  }

  @JsonSetter("year")
  public void setYear(Integer value) {
    put("year", value);
  }

  @JsonSetter("admission_year")
  public void setAdmissionYear(Integer value) {
    put("admission_year", value);
  }

  @JsonSetter("round_code")
  public void setRoundCode(String value) {
    put("round_code", value);
  }

  @JsonSetter("program_id")
  public void setProgramId(String value) {
    put("program_id", value);
  }

  @JsonSetter("entry_year")
  public void setEntryYear(Integer value) {
    put("entry_year", value);
  }

  @JsonSetter("guide_type")
  public void setGuideType(String value) {
    put("guide_type", value);
  }

  @JsonSetter("audience_code")
  public void setAudienceCode(String value) {
    put("audience_code", value);
  }

  @JsonSetter("guide_slug")
  public void setGuideSlug(String value) {
    put("guide_slug", value);
  }

  @JsonSetter("cycle_id")
  public void setCycleId(String value) {
    put("cycle_id", value);
  }

  @JsonSetter("method_id")
  public void setMethodId(String value) {
    put("method_id", value);
  }

  @JsonSetter("policy_type")
  public void setPolicyType(String value) {
    put("policy_type", value);
  }

  @JsonSetter("policy_code")
  public void setPolicyCode(String value) {
    put("policy_code", value);
  }

  @JsonSetter("program_offering_id")
  public void setProgramOfferingId(String value) {
    put("program_offering_id", value);
  }
}
