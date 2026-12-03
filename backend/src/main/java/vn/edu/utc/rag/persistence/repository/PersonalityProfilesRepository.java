package vn.edu.utc.rag.persistence.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.PersonalityProfilesEntity;

public interface PersonalityProfilesRepository
    extends JpaRepository<PersonalityProfilesEntity, Long> {

  List<PersonalityProfilesEntity> findAllByQuestionnaireVersionIdOrderByProfileCodeAsc(Long v);
}
