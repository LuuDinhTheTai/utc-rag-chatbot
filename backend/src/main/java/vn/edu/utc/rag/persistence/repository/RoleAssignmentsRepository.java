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

  @Query(
      value = """
          SELECT DISTINCT p.permission_code
          FROM role_assignments a
          JOIN effective_role_permissions p ON p.role_code = a.role_code
          WHERE a.user_id = :userId
          ORDER BY p.permission_code
          """,
      nativeQuery = true)
  List<String> findPermissionsForUser(@Param("userId") UUID userId);

  @Query(value = "SELECT EXISTS (SELECT 1 FROM roles WHERE code = :role)", nativeQuery = true)
  boolean roleExists(@Param("role") String role);

  boolean existsByUserIdAndRoleCode(UUID userId, String roleCode);

  @Query("""
      select new vn.edu.utc.rag.dto.response.administration.RoleView(r.id,r.roleCode)
      from RoleAssignmentsEntity r where r.userId=:userId order by r.id
      """)
  List<RoleView> findRolesForUser(@Param("userId") UUID userId);

  @Query("""
      select new vn.edu.utc.rag.dto.response.administration.RoleResponse(
          r.id,r.userId,r.roleCode,r.assignedAt)
      from RoleAssignmentsEntity r where r.id=:id
      """)
  Optional<RoleResponse> findDetailsById(@Param("id") Long id);
}
