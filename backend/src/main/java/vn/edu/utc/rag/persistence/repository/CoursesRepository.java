package vn.edu.utc.rag.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.CoursesEntity;

public interface CoursesRepository extends JpaRepository<CoursesEntity, Long> {}
