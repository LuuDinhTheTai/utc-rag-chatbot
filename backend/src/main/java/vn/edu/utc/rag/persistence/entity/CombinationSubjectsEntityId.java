package vn.edu.utc.rag.persistence.entity;

import java.io.Serializable;
import java.util.*;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@EqualsAndHashCode
@NoArgsConstructor
public class CombinationSubjectsEntityId implements Serializable {

  public Short combinationId;

  public String subjectCode;
}
