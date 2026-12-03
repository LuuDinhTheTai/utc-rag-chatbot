package vn.edu.utc.rag.persistence.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import vn.edu.utc.rag.persistence.entity.PersonalityAttemptsEntity;

public interface PersonalityAttemptsRepository
    extends JpaRepository<PersonalityAttemptsEntity, UUID> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<PersonalityAttemptsEntity> findLockedById(UUID id);
}
