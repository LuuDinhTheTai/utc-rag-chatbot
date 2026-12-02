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
@Table(name = "programs")
public class ProgramsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "field_id", columnDefinition = "smallint")
  private Short fieldId;

  @Column(name = "parent_program_id", columnDefinition = "bigint")
  private Long parentProgramId;

  @Column(name = "code", columnDefinition = "text")
  private String code;

  @Column(name = "name", columnDefinition = "text")
  private String name;
}
