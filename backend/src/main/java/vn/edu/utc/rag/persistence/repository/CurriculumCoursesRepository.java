package vn.edu.utc.rag.persistence.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.CurriculumCoursesEntity;
import vn.edu.utc.rag.persistence.entity.CurriculumCoursesEntityId;

public interface CurriculumCoursesRepository
    extends JpaRepository<CurriculumCoursesEntity, CurriculumCoursesEntityId> {

  int deleteByCurriculumVersionId(Long v);

  List<CurriculumCoursesEntity> findAllByCurriculumVersionIdOrderByCourseIdAsc(Long v);
}
