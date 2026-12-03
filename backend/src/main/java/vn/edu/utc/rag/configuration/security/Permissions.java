package vn.edu.utc.rag.configuration.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.edu.utc.rag.exception.ApiException;
import vn.edu.utc.rag.persistence.query.CampusScope;
import vn.edu.utc.rag.persistence.repository.RoleAssignmentsRepository;

@Component
public class Permissions {
  private final RoleAssignmentsRepository repository;

  private final Access access;

  public Permissions(Access access, RoleAssignmentsRepository repository) {
    this.access = access;
    this.repository = repository;
  }

  public UUID check(HttpServletRequest req, Object campus, String... roles) {
    UUID user = access.requireUser(req);
    var assignments = repository.findAllByUserId(user);
    var matching =
        assignments.stream().filter(r -> Arrays.asList(roles).contains(r.getRoleCode())).toList();
    if (matching.isEmpty())
      throw new ApiException(403, "ROLE_REQUIRED", "Required role is missing.");
    if (matching.stream()
        .noneMatch(
            r ->
                r.getCampusId() == null
                    || (campus != null && r.getCampusId().toString().equals(campus.toString()))))
      throw ApiException.missing();
    return user;
  }

  public CampusScope campusScope(HttpServletRequest req, String... roles) {
    UUID user = access.requireUser(req);
    var rows =
        repository.findAllByUserId(user).stream()
            .filter(r -> Arrays.asList(roles).contains(r.getRoleCode()))
            .toList();
    if (rows.isEmpty()) throw new ApiException(403, "ROLE_REQUIRED", "Required role is missing.");
    if (rows.stream().anyMatch(r -> r.getCampusId() == null))
      return new CampusScope(true, Set.of());
    return new CampusScope(
        false,
        rows.stream()
            .map(r -> Short.valueOf(r.getCampusId().toString()))
            .collect(Collectors.toSet()));
  }
}
