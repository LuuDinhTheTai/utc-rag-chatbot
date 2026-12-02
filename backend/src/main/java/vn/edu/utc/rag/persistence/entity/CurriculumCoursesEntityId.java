package vn.edu.utc.rag.persistence.entity;

import java.io.Serializable;
import java.util.*;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@EqualsAndHashCode
@NoArgsConstructor
public class CurriculumCoursesEntityId implements Serializable {

  public Long curriculumVersionId;

  public Long courseId;
}
