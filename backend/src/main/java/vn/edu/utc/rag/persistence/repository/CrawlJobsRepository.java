package vn.edu.utc.rag.persistence.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.CrawlJobsEntity;

public interface CrawlJobsRepository extends JpaRepository<CrawlJobsEntity, Long> {

  List<CrawlJobsEntity> findAllBySourceIdAndStatusIn(Long source, Collection<String> statuses);
}
