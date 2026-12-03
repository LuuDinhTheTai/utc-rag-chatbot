package vn.edu.utc.rag.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.AdmissionMethodsEntity;

public interface AdmissionMethodsRepository extends JpaRepository<AdmissionMethodsEntity, Short> {}
