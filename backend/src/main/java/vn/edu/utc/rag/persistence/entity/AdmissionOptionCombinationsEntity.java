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
@Table(name = "admission_option_combinations")
@IdClass(AdmissionOptionCombinationsEntityId.class)
public class AdmissionOptionCombinationsEntity {

  @Id
  @Column(name = "option_id", columnDefinition = "bigint")
  private Long optionId;

  @Id
  @Column(name = "combination_id", columnDefinition = "smallint")
  private Short combinationId;

  @Column(name = "conditions_text", columnDefinition = "text")
  private String conditionsText;
}
