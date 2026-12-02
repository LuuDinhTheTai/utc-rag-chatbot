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
@Table(name = "admission_options")
public class AdmissionOptionsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "cycle_version_id", columnDefinition = "bigint")
  private Long cycleVersionId;

  @Column(name = "choice_id", columnDefinition = "bigint")
  private Long choiceId;

  @Column(name = "cycle_method_id", columnDefinition = "bigint")
  private Long cycleMethodId;

  @Column(name = "method_quota", columnDefinition = "integer")
  private Integer methodQuota;

  @Column(name = "additional_conditions", columnDefinition = "text")
  private String additionalConditions;
}
