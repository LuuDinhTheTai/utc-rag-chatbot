package vn.edu.utc.rag.persistence.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.utc.rag.persistence.entity.ScoreRuleBandsEntity;

public interface ScoreRuleBandsRepository extends JpaRepository<ScoreRuleBandsEntity, Long> {

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      "delete from ScoreRuleBandsEntity e where e.ruleInputId in (select i.id from"
          + " ScoreRuleInputsEntity i where i.ruleVersionId=:version)")
  int deleteByRuleVersion(@Param("version") Long version);

  List<ScoreRuleBandsEntity> findAllByRuleInputIdOrderByIdAsc(Long id);

  List<ScoreRuleBandsEntity> findAllByRuleInputIdAndMatchCodeIsNotNullOrderByIdAsc(Long id);
}
