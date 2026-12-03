package vn.edu.utc.rag.persistence.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.CampusesEntity;

public interface CampusesRepository extends JpaRepository<CampusesEntity, Short> {

  Optional<CampusesEntity> findByCode(String code);
}
