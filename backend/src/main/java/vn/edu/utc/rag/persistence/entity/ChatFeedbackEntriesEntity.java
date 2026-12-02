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
@Table(name = "chat_feedback_entries")
public class ChatFeedbackEntriesEntity {

  @Id
  @Column(name = "answer_id", columnDefinition = "uuid")
  private UUID answerId;

  @Column(name = "message_id", columnDefinition = "uuid")
  private UUID messageId;

  @Column(name = "is_helpful", columnDefinition = "boolean")
  private Boolean isHelpful;

  @Column(name = "comment_text", columnDefinition = "text")
  private String commentText;

  @Column(name = "created_at", columnDefinition = "timestamptz")
  private Instant createdAt;
}
