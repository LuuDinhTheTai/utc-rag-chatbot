package vn.edu.utc.rag.persistence.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "personality_attempts")
public class PersonalityAttemptsEntity implements Persistable<UUID> {

  @Id
  @Column(name = "id", columnDefinition = "uuid")
  private UUID id = UUID.randomUUID();

  @Column(name = "questionnaire_version_id", columnDefinition = "bigint")
  private Long questionnaireVersionId;

  @Column(name = "owner_user_id", columnDefinition = "uuid")
  private UUID ownerUserId;

  @Column(name = "guest_token_hash", columnDefinition = "text")
  private String guestTokenHash;

  @Column(name = "status", columnDefinition = "text")
  private String status;

  @Column(name = "profile_id", columnDefinition = "bigint")
  private Long profileId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "score_summary", columnDefinition = "jsonb")
  private Map<String, Object> scoreSummary;

  @Column(name = "created_at", columnDefinition = "timestamptz")
  private Instant createdAt;

  @Column(name = "completed_at", columnDefinition = "timestamptz")
  private Instant completedAt;

  @Column(name = "expires_at", columnDefinition = "timestamptz")
  private Instant expiresAt;

  @Column(name = "saved_at", columnDefinition = "timestamptz")
  private Instant savedAt;

  @Getter(AccessLevel.NONE)
  @Setter(AccessLevel.NONE)
  @Transient
  private boolean fresh = true;

  @JsonIgnore
  @Override
  public boolean isNew() {
    return fresh;
  }

  @PostLoad
  @PostPersist
  public void markStored() {
    fresh = false;
  }
}
