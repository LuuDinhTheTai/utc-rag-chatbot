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
@Table(name = "admission_methods")
public class AdmissionMethodsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "smallint")
  private Short id;

  @Column(name = "code", columnDefinition = "text")
  private String code;

  @Column(name = "name", columnDefinition = "text")
  private String name;
}
