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
@Table(name = "score_rule_bands")
public class ScoreRuleBandsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "rule_input_id", columnDefinition = "bigint")
  private Long ruleInputId;

  @Column(name = "match_code", columnDefinition = "text")
  private String matchCode;

  @Column(name = "lower_bound", columnDefinition = "numeric")
  private BigDecimal lowerBound;

  @Column(name = "upper_bound", columnDefinition = "numeric")
  private BigDecimal upperBound;

  @Column(name = "converted_value", columnDefinition = "numeric")
  private BigDecimal convertedValue;
}
