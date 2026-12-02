package vn.edu.utc.rag.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "curriculum_versions")
public class CurriculumVersionsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "program_offering_id", columnDefinition = "bigint")
  private Long programOfferingId;

  @Column(name = "version_no", columnDefinition = "integer")
  private Integer versionNo;

  @Column(name = "duration_months", columnDefinition = "smallint")
  private Short durationMonths;

  @Column(name = "total_credits", columnDefinition = "smallint")
  private Short totalCredits;

  @Column(name = "objectives", columnDefinition = "text")
  private String objectives;

  @Column(name = "learning_outcomes", columnDefinition = "text")
  private String learningOutcomes;

  @Column(name = "career_paths", columnDefinition = "text")
  private String careerPaths;

  @Column(name = "status", columnDefinition = "text")
  private String status;

  @Column(name = "source_revision_id", columnDefinition = "bigint")
  private Long sourceRevisionId;

  @Column(name = "reviewed_by", columnDefinition = "uuid")
  private UUID reviewedBy;

  @Column(name = "published_at", columnDefinition = "timestamptz")
  private Instant publishedAt;

  @Column(name = "updated_at", columnDefinition = "timestamptz")
  private Instant updatedAt;

  @Column(name = "lock_version", columnDefinition = "bigint")
  private Long lockVersion = 0L;
}
