package vn.edu.utc.rag.dto.request.chat;

import com.fasterxml.jackson.annotation.JsonSetter;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class SendMessageRequest extends RequestBody {
  @JsonSetter("client_message_id")
  public void setClientMessageId(String value) {
    put("client_message_id", value);
  }

  @JsonSetter("content")
  public void setContent(String value) {
    put("content", value);
  }
}
