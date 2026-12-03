package vn.edu.utc.rag.persistence.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.utc.rag.dto.response.administration.RoleResponse;
import vn.edu.utc.rag.dto.response.administration.RoleView;
import vn.edu.utc.rag.persistence.entity.RoleAssignmentsEntity;

public interface RoleAssignmentsRepository extends JpaRepository<RoleAssignmentsEntity, Long> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<RoleAssignmentsEntity> findLockedById(Long id);

  List<RoleAssignmentsEntity> findAllByUserId(UUID id);

  @Query(
      "select new"
          + " vn.edu.utc.rag.dto.response.administration.RoleView(r.id,r.roleCode,c.code)"
          + " from RoleAssignmentsEntity r left join CampusesEntity c on c.id=r.campusId where"
          + " r.userId=:userId order by r.id")
  List<RoleView> findRolesForUser(@Param("userId") UUID userId);

  @Query(
      "select new"
          + " vn.edu.utc.rag.dto.response.administration.RoleResponse(r.id,r.userId,r.roleCode,c.code,r.assignedAt)"
          + " from RoleAssignmentsEntity r left join CampusesEntity c on c.id=r.campusId where"
          + " r.id=:id")
  Optional<RoleResponse> findDetailsById(@Param("id") Long id);
}
