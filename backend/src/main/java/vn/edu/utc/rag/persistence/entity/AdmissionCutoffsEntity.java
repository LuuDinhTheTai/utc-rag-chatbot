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
@Table(name = "admission_cutoffs")
public class AdmissionCutoffsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "option_id", columnDefinition = "bigint")
  private Long optionId;

  @Column(name = "combination_id", columnDefinition = "smallint")
  private Short combinationId;

  @Column(name = "score", columnDefinition = "numeric")
  private BigDecimal score;

  @Column(name = "scale_code", columnDefinition = "text")
  private String scaleCode;

  @Column(name = "source_revision_id", columnDefinition = "bigint")
  private Long sourceRevisionId;
}
