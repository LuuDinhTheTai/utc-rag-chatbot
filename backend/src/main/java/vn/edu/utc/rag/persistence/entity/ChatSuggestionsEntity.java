package vn.edu.utc.rag.persistence.entity;

import jakarta.persistence.*;
import java.util.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "chat_suggestions")
public class ChatSuggestionsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "topic_code", columnDefinition = "text")
  private String topicCode;

  @Column(name = "question_text", columnDefinition = "text")
  private String questionText;

  @Column(name = "display_order", columnDefinition = "smallint")
  private Short displayOrder;

  @Column(name = "enabled", columnDefinition = "boolean")
  private Boolean enabled;
}
