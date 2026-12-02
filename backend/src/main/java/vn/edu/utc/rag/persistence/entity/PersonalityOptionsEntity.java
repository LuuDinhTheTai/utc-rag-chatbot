package vn.edu.utc.rag.persistence.entity;

import jakarta.persistence.*;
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
@Table(name = "personality_options")
public class PersonalityOptionsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "question_id", columnDefinition = "bigint")
  private Long questionId;

  @Column(name = "position", columnDefinition = "smallint")
  private Short position;

  @Column(name = "label", columnDefinition = "text")
  private String label;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "score_weights", columnDefinition = "jsonb")
  private Map<String, Object> scoreWeights;
}
