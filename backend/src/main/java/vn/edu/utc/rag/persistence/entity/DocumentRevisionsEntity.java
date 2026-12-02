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
@Table(name = "document_revisions")
public class DocumentRevisionsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "document_id", columnDefinition = "bigint")
  private Long documentId;

  @Column(name = "crawl_job_id", columnDefinition = "bigint")
  private Long crawlJobId;

  @Column(name = "uploaded_by", columnDefinition = "uuid")
  private UUID uploadedBy;

  @Column(name = "reviewed_by", columnDefinition = "uuid")
  private UUID reviewedBy;

  @Column(name = "campus_id", columnDefinition = "smallint")
  private Short campusId;

  @Column(name = "admission_year", columnDefinition = "smallint")
  private Short admissionYear;

  @Column(name = "title", columnDefinition = "text")
  private String title;

  @Column(name = "official_url", columnDefinition = "text")
  private String officialUrl;

  @Column(name = "storage_key", columnDefinition = "text")
  private String storageKey;

  @Column(name = "content_hash", columnDefinition = "text")
  private String contentHash;

  @Column(name = "pipeline_key", columnDefinition = "text")
  private String pipelineKey;

  @Column(name = "embedding_model", columnDefinition = "text")
  private String embeddingModel;

  @Column(name = "status", columnDefinition = "text")
  private String status;

  @Column(name = "published_at", columnDefinition = "timestamptz")
  private Instant publishedAt;

  @Column(name = "updated_at", columnDefinition = "timestamptz")
  private Instant updatedAt;

  @Column(name = "source_verified", columnDefinition = "boolean")
  private Boolean sourceVerified = false;

  @Column(name = "revoked_at", columnDefinition = "timestamptz")
  private Instant revokedAt;

  @Column(name = "revocation_reason", columnDefinition = "text")
  private String revocationReason;

  @Column(name = "lock_version", columnDefinition = "bigint")
  private Long lockVersion = 0L;
}
