package vn.edu.utc.rag.configuration.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.utc.rag.exception.ApiException;
import vn.edu.utc.rag.persistence.repository.RoleAssignmentsRepository;

@Component
public class Permissions {
  private final Access access;
  private final RoleAssignmentsRepository repository;

  public Permissions(Access access, RoleAssignmentsRepository repository) {
    this.access = access;
    this.repository = repository;
  }

  public UUID check(HttpServletRequest req, Permission permission) {
    UUID user = access.requireUser(req);
    if (!repository.findPermissionsForUser(user).contains(permission.name())) {
      throw new ApiException(403, "ROLE_REQUIRED", "Required permission is missing.");
    }
    return user;
  }
}
