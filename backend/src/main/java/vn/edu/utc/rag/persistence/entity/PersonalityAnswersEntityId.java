package vn.edu.utc.rag.persistence.entity;

import java.io.Serializable;
import java.util.*;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@EqualsAndHashCode
@NoArgsConstructor
public class PersonalityAnswersEntityId implements Serializable {

  public UUID attemptId;

  public Long questionId;
}
