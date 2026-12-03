package vn.edu.utc.rag.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.ProfileProgramRecommendationsEntity;
import vn.edu.utc.rag.persistence.entity.ProfileProgramRecommendationsEntityId;

public interface ProfileProgramRecommendationsRepository
    extends JpaRepository<
        ProfileProgramRecommendationsEntity, ProfileProgramRecommendationsEntityId> {}
