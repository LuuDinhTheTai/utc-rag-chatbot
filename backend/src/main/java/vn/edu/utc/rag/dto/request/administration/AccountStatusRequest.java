package vn.edu.utc.rag.dto.request.administration;

import com.fasterxml.jackson.annotation.JsonSetter;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class AccountStatusRequest extends RequestBody {
  @JsonSetter("status")
  public void setStatus(String value) {
    put("status", value);
  }
}
