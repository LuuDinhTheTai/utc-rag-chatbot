package vn.edu.utc.rag.dto.request.identity;

import com.fasterxml.jackson.annotation.JsonSetter;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class AuthenticationRequest extends RequestBody {
  @JsonSetter("email")
  public void setEmail(String value) {
    put("email", value);
  }

  @JsonSetter("password")
  public void setPassword(String value) {
    put("password", value);
  }
}
