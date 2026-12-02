package vn.edu.utc.rag.dto.request.chat;

import com.fasterxml.jackson.annotation.JsonSetter;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class MessageFeedbackRequest extends RequestBody {
  @JsonSetter("is_helpful")
  public void setIsHelpful(Boolean value) {
    put("is_helpful", value);
  }

  @JsonSetter("comment_text")
  public void setCommentText(String value) {
    put("comment_text", value);
  }
}
