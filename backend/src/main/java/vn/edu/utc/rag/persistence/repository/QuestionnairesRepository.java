package vn.edu.utc.rag.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.QuestionnairesEntity;

public interface QuestionnairesRepository extends JpaRepository<QuestionnairesEntity, Long> {}
