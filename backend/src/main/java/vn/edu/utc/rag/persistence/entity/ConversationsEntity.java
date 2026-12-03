package vn.edu.utc.rag.persistence.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.domain.Persistable;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "conversations")
public class ConversationsEntity implements Persistable<UUID> {

  @Id
  @Column(name = "id", columnDefinition = "uuid")
  private UUID id = UUID.randomUUID();

  @Column(name = "owner_user_id", columnDefinition = "uuid")
  private UUID ownerUserId;

  @Column(name = "guest_token_hash", columnDefinition = "text")
  private String guestTokenHash;

  @Column(name = "display_title", columnDefinition = "text")
  private String displayTitle;

  @Column(name = "expires_at", columnDefinition = "timestamptz")
  private Instant expiresAt;

  @Column(name = "created_at", columnDefinition = "timestamptz")
  private Instant createdAt;

  @Column(name = "updated_at", columnDefinition = "timestamptz")
  private Instant updatedAt;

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
