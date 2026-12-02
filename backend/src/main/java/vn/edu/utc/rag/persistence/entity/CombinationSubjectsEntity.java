package vn.edu.utc.rag.persistence.entity;

import jakarta.persistence.*;
import java.util.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "combination_subjects")
@IdClass(CombinationSubjectsEntityId.class)
public class CombinationSubjectsEntity {

  @Id
  @Column(name = "combination_id", columnDefinition = "smallint")
  private Short combinationId;

  @Id
  @Column(name = "subject_code", columnDefinition = "text")
  private String subjectCode;

  @Column(name = "position", columnDefinition = "smallint")
  private Short position;
}
