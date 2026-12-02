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
@Table(name = "cycle_methods")
public class CycleMethodsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "cycle_version_id", columnDefinition = "bigint")
  private Long cycleVersionId;

  @Column(name = "method_id", columnDefinition = "smallint")
  private Short methodId;

  @Column(name = "eligibility_text", columnDefinition = "text")
  private String eligibilityText;

  @Column(name = "source_revision_id", columnDefinition = "bigint")
  private Long sourceRevisionId;
}
