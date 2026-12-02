package vn.edu.utc.rag.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "score_rule_versions")
public class ScoreRuleVersionsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "score_rule_id", columnDefinition = "bigint")
  private Long scoreRuleId;

  @Column(name = "version_no", columnDefinition = "integer")
  private Integer versionNo;

  @Column(name = "status", columnDefinition = "text")
  private String status;

  @Column(name = "source_revision_id", columnDefinition = "bigint")
  private Long sourceRevisionId;

  @Column(name = "reviewed_by", columnDefinition = "uuid")
  private UUID reviewedBy;

  @Column(name = "formula_key", columnDefinition = "text")
  private String formulaKey;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "formula_config", columnDefinition = "jsonb")
  private Map<String, Object> formulaConfig;

  @Column(name = "output_scale_code", columnDefinition = "text")
  private String outputScaleCode;

  @Column(name = "published_at", columnDefinition = "timestamptz")
  private Instant publishedAt;

  @Column(name = "updated_at", columnDefinition = "timestamptz")
  private Instant updatedAt;

  @Column(name = "lock_version", columnDefinition = "bigint")
  private Long lockVersion = 0L;
}
