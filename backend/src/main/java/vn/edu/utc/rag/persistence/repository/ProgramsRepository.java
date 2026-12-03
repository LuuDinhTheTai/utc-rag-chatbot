package vn.edu.utc.rag.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.ProgramsEntity;

public interface ProgramsRepository extends JpaRepository<ProgramsEntity, Long> {}
