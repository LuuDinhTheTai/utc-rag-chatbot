package vn.edu.utc.rag.persistence.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import vn.edu.utc.rag.persistence.entity.KnowledgeDocumentsEntity;

public interface KnowledgeDocumentsRepository
    extends JpaRepository<KnowledgeDocumentsEntity, Long> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<KnowledgeDocumentsEntity> findLockedById(Long id);
}
