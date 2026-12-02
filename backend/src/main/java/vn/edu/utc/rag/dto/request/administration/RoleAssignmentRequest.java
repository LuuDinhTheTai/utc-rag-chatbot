package vn.edu.utc.rag.dto.request.administration;

import com.fasterxml.jackson.annotation.JsonSetter;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class RoleAssignmentRequest extends RequestBody {
  @JsonSetter("role_code")
  public void setRoleCode(String value) {
    put("role_code", value);
  }

  @JsonSetter("campus_code")
  public void setCampusCode(String value) {
    put("campus_code", value);
  }
}
