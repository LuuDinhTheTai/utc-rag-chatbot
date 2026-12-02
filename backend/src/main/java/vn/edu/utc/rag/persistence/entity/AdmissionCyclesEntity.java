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
@Table(name = "admission_cycles")
public class AdmissionCyclesEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "campus_id", columnDefinition = "smallint")
  private Short campusId;

  @Column(name = "admission_year", columnDefinition = "smallint")
  private Short admissionYear;

  @Column(name = "round_code", columnDefinition = "text")
  private String roundCode;

  @Column(name = "publication_version", columnDefinition = "bigint")
  private Long publicationVersion = 0L;
}
