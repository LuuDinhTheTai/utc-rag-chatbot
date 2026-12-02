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
@Table(name = "personality_answers")
@IdClass(PersonalityAnswersEntityId.class)
public class PersonalityAnswersEntity {

  @Id
  @Column(name = "attempt_id", columnDefinition = "uuid")
  private UUID attemptId;

  @Id
  @Column(name = "question_id", columnDefinition = "bigint")
  private Long questionId;

  @Column(name = "option_id", columnDefinition = "bigint")
  private Long optionId;

  @Column(name = "questionnaire_version_id", columnDefinition = "bigint")
  private Long questionnaireVersionId;
}
