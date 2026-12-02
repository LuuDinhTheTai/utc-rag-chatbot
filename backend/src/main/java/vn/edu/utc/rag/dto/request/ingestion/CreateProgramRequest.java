package vn.edu.utc.rag.dto.request.ingestion;

import com.fasterxml.jackson.annotation.JsonSetter;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class CreateProgramRequest extends RequestBody {
  @JsonSetter("field_id")
  public void setFieldId(String value) {
    put("field_id", value);
  }

  @JsonSetter("parent_program_id")
  public void setParentProgramId(String value) {
    put("parent_program_id", value);
  }

  @JsonSetter("code")
  public void setCode(String value) {
    put("code", value);
  }

  @JsonSetter("name")
  public void setName(String value) {
    put("name", value);
  }
}
