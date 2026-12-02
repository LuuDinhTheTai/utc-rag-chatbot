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
@Table(name = "questionnaire_versions")
public class QuestionnaireVersionsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "questionnaire_id", columnDefinition = "bigint")
  private Long questionnaireId;

  @Column(name = "version_no", columnDefinition = "integer")
  private Integer versionNo;

  @Column(name = "status", columnDefinition = "text")
  private String status;

  @Column(name = "instructions", columnDefinition = "text")
  private String instructions;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "scoring_config", columnDefinition = "jsonb")
  private Map<String, Object> scoringConfig;
}
