package vn.edu.utc.rag.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.AuditEventsEntity;

public interface AuditEventsRepository extends JpaRepository<AuditEventsEntity, Long> {}
