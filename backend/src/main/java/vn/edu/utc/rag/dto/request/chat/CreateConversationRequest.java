package vn.edu.utc.rag.dto.request.chat;

import com.fasterxml.jackson.annotation.JsonSetter;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class CreateConversationRequest extends RequestBody {
  @JsonSetter("display_title")
  public void setDisplayTitle(String value) {
    put("display_title", value);
  }
}
