package vn.edu.utc.rag.dto.request;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import java.util.LinkedHashMap;
import java.util.Map;

/** Preserves omitted fields, explicit nulls, and unknown fields for service validation. */
public abstract class RequestBody {
  private final Map<String, Object> values = new LinkedHashMap<>();

  @JsonAnySetter
  public final void put(String name, Object value) {
    values.put(name, value);
  }

  public final Map<String, Object> toMap() {
    return new LinkedHashMap<>(values);
  }
}
