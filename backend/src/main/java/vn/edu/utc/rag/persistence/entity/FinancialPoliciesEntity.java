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
@Table(name = "financial_policies")
public class FinancialPoliciesEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "campus_id", columnDefinition = "smallint")
  private Short campusId;

  @Column(name = "entry_year", columnDefinition = "smallint")
  private Short entryYear;

  @Column(name = "program_offering_id", columnDefinition = "bigint")
  private Long programOfferingId;

  @Column(name = "policy_type", columnDefinition = "text")
  private String policyType;

  @Column(name = "policy_code", columnDefinition = "text")
  private String policyCode;

  @Column(name = "publication_version", columnDefinition = "bigint")
  private Long publicationVersion = 0L;
}
