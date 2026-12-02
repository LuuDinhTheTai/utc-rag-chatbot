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
}
