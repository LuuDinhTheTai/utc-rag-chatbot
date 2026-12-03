package vn.edu.utc.rag.persistence.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.ScoreRuleInputsEntity;

public interface ScoreRuleInputsRepository extends JpaRepository<ScoreRuleInputsEntity, Long> {

  int deleteByRuleVersionId(Long v);

  List<ScoreRuleInputsEntity> findAllByRuleVersionIdOrderByIdAsc(Long v);
}
