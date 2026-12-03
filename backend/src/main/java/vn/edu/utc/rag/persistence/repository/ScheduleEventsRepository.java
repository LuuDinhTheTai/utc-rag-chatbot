package vn.edu.utc.rag.persistence.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.ScheduleEventsEntity;

public interface ScheduleEventsRepository extends JpaRepository<ScheduleEventsEntity, Long> {

  List<ScheduleEventsEntity> findAllByCycleVersionIdOrderByStartsAtAscIdAsc(Long version);

  List<ScheduleEventsEntity> findAllByGuideVersionIdOrderByStartsAtAscIdAsc(Long version);

  void deleteByCycleVersionId(Long version);

  void deleteByGuideVersionId(Long version);
}
