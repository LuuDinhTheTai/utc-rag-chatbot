package vn.edu.utc.rag.persistence.repository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.PersonalityAnswersEntity;
import vn.edu.utc.rag.persistence.entity.PersonalityAnswersEntityId;

public interface PersonalityAnswersRepository
    extends JpaRepository<PersonalityAnswersEntity, PersonalityAnswersEntityId> {

  int deleteByAttemptId(UUID id);
}
