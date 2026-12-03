package vn.edu.utc.rag.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.CombinationSubjectsEntity;
import vn.edu.utc.rag.persistence.entity.CombinationSubjectsEntityId;

public interface CombinationSubjectsRepository
    extends JpaRepository<CombinationSubjectsEntity, CombinationSubjectsEntityId> {}
