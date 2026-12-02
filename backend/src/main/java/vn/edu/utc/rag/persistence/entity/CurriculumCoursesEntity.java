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
@Table(name = "curriculum_courses")
@IdClass(CurriculumCoursesEntityId.class)
public class CurriculumCoursesEntity {

  @Id
  @Column(name = "curriculum_version_id", columnDefinition = "bigint")
  private Long curriculumVersionId;

  @Id
  @Column(name = "course_id", columnDefinition = "bigint")
  private Long courseId;

  @Column(name = "course_title", columnDefinition = "text")
  private String courseTitle;

  @Column(name = "credits", columnDefinition = "smallint")
  private Short credits;

  @Column(name = "course_group", columnDefinition = "text")
  private String courseGroup;

  @Column(name = "suggested_term", columnDefinition = "smallint")
  private Short suggestedTerm;
}
