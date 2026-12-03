package vn.edu.utc.rag.persistence.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import vn.edu.utc.rag.persistence.entity.DocumentRevisionsEntity;

public interface DocumentRevisionsRepository
    extends JpaRepository<DocumentRevisionsEntity, Long>,
        JpaSpecificationExecutor<DocumentRevisionsEntity> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<DocumentRevisionsEntity> findLockedById(Long id);

  @Lock(LockModeType.PESSIMISTIC_READ)
  Optional<DocumentRevisionsEntity> findByIdAndStatusAndSourceVerifiedTrueAndRevokedAtIsNull(
      Long id, String statusValue);

  Long countByStatusAndSourceVerifiedTrueAndRevokedAtIsNull(String statusValue);

  List<DocumentRevisionsEntity> findAllByDocumentIdAndStatus(Long d, String statusValue);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<DocumentRevisionsEntity> findByIdAndDocumentId(Long v, Long d);

  @Lock(LockModeType.PESSIMISTIC_READ)
  Optional<DocumentRevisionsEntity> findByIdAndRevokedAtIsNullAndSourceVerifiedTrue(Long id);
}
