package vn.edu.utc.rag.persistence.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.QuestionnaireVersionsEntity;

public interface QuestionnaireVersionsRepository
    extends JpaRepository<QuestionnaireVersionsEntity, Long> {

  Optional<QuestionnaireVersionsEntity> findByIdAndQuestionnaireIdAndStatus(
      Long v, Long q, String statusValue);

  Optional<QuestionnaireVersionsEntity> findByIdAndStatus(Long id, String statusValue);
}
