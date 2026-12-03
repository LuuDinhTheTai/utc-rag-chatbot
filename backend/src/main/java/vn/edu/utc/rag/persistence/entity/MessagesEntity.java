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
@Table(name = "messages")
public class MessagesEntity implements Persistable<UUID> {

  @Id
  @Column(name = "id", columnDefinition = "uuid")
  private UUID id = UUID.randomUUID();

  @Column(name = "conversation_id", columnDefinition = "uuid")
  private UUID conversationId;

  @Column(name = "position", columnDefinition = "integer")
  private Integer position;

  @Column(name = "author_type", columnDefinition = "text")
  private String authorType;

  @Column(name = "body", columnDefinition = "text")
  private String body;

  @Column(name = "created_at", columnDefinition = "timestamptz")
  private Instant createdAt;

  @Column(name = "answer_status", columnDefinition = "text")
  private String answerStatus;

  @Column(name = "reply_to_id", columnDefinition = "uuid")
  private UUID replyToId;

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
