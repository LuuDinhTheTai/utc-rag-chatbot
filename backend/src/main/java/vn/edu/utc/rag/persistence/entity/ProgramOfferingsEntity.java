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
@Table(name = "program_offerings")
public class ProgramOfferingsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "program_id", columnDefinition = "bigint")
  private Long programId;

  @Column(name = "campus_id", columnDefinition = "smallint")
  private Short campusId;

  @Column(name = "entry_year", columnDefinition = "smallint")
  private Short entryYear;

  @Column(name = "publication_version", columnDefinition = "bigint")
  private Long publicationVersion = 0L;

  private boolean listed;

  private Integer quota;

  @Column(name = "tuition_min_vnd")
  private Long tuitionMinVnd;

  @Column(name = "tuition_max_vnd")
  private Long tuitionMaxVnd;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "admission_methods", columnDefinition = "jsonb")
  private List<String> admissionMethods = List.of();

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "combination_codes", columnDefinition = "jsonb")
  private List<String> combinationCodes = List.of();

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "program_tags", columnDefinition = "jsonb")
  private List<String> programTags = List.of();

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "displayed_cutoff", columnDefinition = "jsonb")
  private Map<String, Object> displayedCutoff;
}
