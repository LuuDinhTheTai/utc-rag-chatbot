package vn.edu.utc.rag.dto.request.ingestion;

import com.fasterxml.jackson.annotation.JsonSetter;
import vn.edu.utc.rag.dto.request.RequestBody;

public final class CreateCrawlJobRequest extends RequestBody {
  @JsonSetter("source_id")
  public void setSourceId(String value) {
    put("source_id", value);
  }
}
