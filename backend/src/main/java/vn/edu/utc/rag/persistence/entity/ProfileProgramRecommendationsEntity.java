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
@Table(name = "profile_program_recommendations")
@IdClass(ProfileProgramRecommendationsEntityId.class)
public class ProfileProgramRecommendationsEntity {

  @Id
  @Column(name = "profile_id", columnDefinition = "bigint")
  private Long profileId;

  @Id
  @Column(name = "program_id", columnDefinition = "bigint")
  private Long programId;

  @Column(name = "rank_score", columnDefinition = "numeric")
  private BigDecimal rankScore;

  @Column(name = "rationale", columnDefinition = "text")
  private String rationale;
}
