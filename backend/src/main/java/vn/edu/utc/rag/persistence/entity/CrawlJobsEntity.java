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
@Table(name = "crawl_jobs")
public class CrawlJobsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "source_id", columnDefinition = "bigint")
  private Long sourceId;

  @Column(name = "requested_by", columnDefinition = "uuid")
  private UUID requestedBy;

  @Column(name = "status", columnDefinition = "text")
  private String status;

  @Column(name = "run_after", columnDefinition = "timestamptz")
  private Instant runAfter;

  @Column(name = "lease_until", columnDefinition = "timestamptz")
  private Instant leaseUntil;

  @Column(name = "claim_token", columnDefinition = "uuid")
  private UUID claimToken;

  @Column(name = "attempt_no", columnDefinition = "integer")
  private Integer attemptNo;
}
