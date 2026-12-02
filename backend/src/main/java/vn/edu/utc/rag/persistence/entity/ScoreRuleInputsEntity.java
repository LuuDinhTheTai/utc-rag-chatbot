package vn.edu.utc.rag.persistence.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "score_rule_inputs")
public class ScoreRuleInputsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "rule_version_id", columnDefinition = "bigint")
  private Long ruleVersionId;

  @Column(name = "input_kind", columnDefinition = "text")
  private String inputKind;

  @Column(name = "input_code", columnDefinition = "text")
  private String inputCode;

  @Column(name = "label", columnDefinition = "text")
  private String label;

  @Column(name = "is_required", columnDefinition = "boolean")
  private Boolean isRequired;

  @Column(name = "min_value", columnDefinition = "numeric")
  private BigDecimal minValue;

  @Column(name = "max_value", columnDefinition = "numeric")
  private BigDecimal maxValue;
}
