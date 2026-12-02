package vn.edu.utc.rag.dto.request.ingestion;

import com.fasterxml.jackson.annotation.JsonSetter;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class RevokeDocumentRequest extends RequestBody {
  @JsonSetter("reason")
  public void setReason(String value) {
    put("reason", value);
  }
}
