package vn.edu.utc.rag.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.SubjectCombinationsEntity;

public interface SubjectCombinationsRepository
    extends JpaRepository<SubjectCombinationsEntity, Short> {}
