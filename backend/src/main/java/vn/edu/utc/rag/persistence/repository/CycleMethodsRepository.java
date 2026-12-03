package vn.edu.utc.rag.persistence.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.utc.rag.persistence.entity.CycleMethodsEntity;

public interface CycleMethodsRepository extends JpaRepository<CycleMethodsEntity, Long> {

  int deleteByCycleVersionId(Long v);

  @Query(
      "select e.sourceRevisionId from CycleMethodsEntity e where e.cycleVersionId=:version and"
          + " e.sourceRevisionId is not null")
  List<Long> findSourceIdsByVersion(@Param("version") Long version);

  List<CycleMethodsEntity> findAllByCycleVersionIdOrderByIdAsc(Long v);
}
