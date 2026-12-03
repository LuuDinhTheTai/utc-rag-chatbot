package vn.edu.utc.rag.persistence.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.utc.rag.persistence.entity.PersonalityOptionsEntity;

public interface PersonalityOptionsRepository
    extends JpaRepository<PersonalityOptionsEntity, Long> {

  @Query(
      "select o from PersonalityOptionsEntity o join PersonalityAnswersEntity a on a.optionId=o.id"
          + " where a.attemptId=:attempt")
  List<PersonalityOptionsEntity> findAnsweredOptions(@Param("attempt") UUID attempt);
}
