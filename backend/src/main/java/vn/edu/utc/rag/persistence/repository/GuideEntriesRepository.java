package vn.edu.utc.rag.persistence.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.GuideEntriesEntity;

public interface GuideEntriesRepository extends JpaRepository<GuideEntriesEntity, Long> {

  int deleteByGuideVersionId(Long v);

  List<GuideEntriesEntity> findAllByGuideVersionIdOrderByPositionAscIdAsc(Long v);
}
