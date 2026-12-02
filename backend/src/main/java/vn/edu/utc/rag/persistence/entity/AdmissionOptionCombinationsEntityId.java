package vn.edu.utc.rag.persistence.entity;

import java.io.Serializable;
import java.util.*;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@EqualsAndHashCode
@NoArgsConstructor
public class AdmissionOptionCombinationsEntityId implements Serializable {

  public Long optionId;

  public Short combinationId;
}
