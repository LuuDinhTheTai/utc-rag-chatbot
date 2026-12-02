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
@Table(name = "personality_profiles")
public class PersonalityProfilesEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "questionnaire_version_id", columnDefinition = "bigint")
  private Long questionnaireVersionId;

  @Column(name = "profile_code", columnDefinition = "text")
  private String profileCode;

  @Column(name = "name", columnDefinition = "text")
  private String name;

  @Column(name = "description", columnDefinition = "text")
  private String description;
}
