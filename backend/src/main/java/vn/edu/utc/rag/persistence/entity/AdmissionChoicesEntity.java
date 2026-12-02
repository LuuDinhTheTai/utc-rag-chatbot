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
@Table(name = "admission_choices")
public class AdmissionChoicesEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "cycle_version_id", columnDefinition = "bigint")
  private Long cycleVersionId;

  @Column(name = "program_offering_id", columnDefinition = "bigint")
  private Long programOfferingId;

  @Column(name = "total_quota", columnDefinition = "integer")
  private Integer totalQuota;

  @Column(name = "source_revision_id", columnDefinition = "bigint")
  private Long sourceRevisionId;
}
