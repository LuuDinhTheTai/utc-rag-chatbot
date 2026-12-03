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
@Table(name = "users")
public class UsersEntity implements Persistable<UUID> {

  @Id
  @Column(name = "id", columnDefinition = "uuid")
  private UUID id = UUID.randomUUID();

  @Column(name = "email", columnDefinition = "text")
  private String email;

  @Column(name = "password_hash", columnDefinition = "text")
  private String passwordHash;

  @Column(name = "status", columnDefinition = "text")
  private String status;

  @Column(name = "auth_epoch", columnDefinition = "integer")
  private Integer authEpoch;

  @Column(name = "created_at", columnDefinition = "timestamptz")
  private Instant createdAt;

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
