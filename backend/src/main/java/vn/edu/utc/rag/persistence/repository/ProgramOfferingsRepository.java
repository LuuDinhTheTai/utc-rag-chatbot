package vn.edu.utc.rag.persistence.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import vn.edu.utc.rag.persistence.entity.ProgramOfferingsEntity;

public interface ProgramOfferingsRepository extends JpaRepository<ProgramOfferingsEntity, Long> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<ProgramOfferingsEntity> findLockedById(Long id);
}
