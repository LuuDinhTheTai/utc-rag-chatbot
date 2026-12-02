package vn.edu.utc.rag.dto.request.common;

import com.fasterxml.jackson.annotation.JsonSetter;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class PublicationRequest extends RequestBody {
  @JsonSetter("version_id")
  public void setVersionId(String value) {
    put("version_id", value);
  }
}
