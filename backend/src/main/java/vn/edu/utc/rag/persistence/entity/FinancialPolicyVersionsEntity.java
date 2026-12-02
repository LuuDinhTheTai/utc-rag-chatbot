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
@Table(name = "financial_policy_versions")
public class FinancialPolicyVersionsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "policy_id", columnDefinition = "bigint")
  private Long policyId;

  @Column(name = "version_no", columnDefinition = "integer")
  private Integer versionNo;

  @Column(name = "status", columnDefinition = "text")
  private String status;

  @Column(name = "title", columnDefinition = "text")
  private String title;

  @Column(name = "amount_vnd", columnDefinition = "bigint")
  private Long amountVnd;

  @Column(name = "charge_unit", columnDefinition = "text")
  private String chargeUnit;

  @Column(name = "eligibility_text", columnDefinition = "text")
  private String eligibilityText;

  @Column(name = "due_at", columnDefinition = "timestamptz")
  private Instant dueAt;

  @Column(name = "body", columnDefinition = "text")
  private String body;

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
