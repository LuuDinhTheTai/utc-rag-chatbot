package vn.edu.utc.rag.service.administration;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.utc.rag.configuration.security.Permission;
import vn.edu.utc.rag.configuration.security.Permissions;
import vn.edu.utc.rag.configuration.validation.Input;
import vn.edu.utc.rag.configuration.web.pagination.PageRequestFactory;
import vn.edu.utc.rag.dto.response.administration.AccountResponse;
import vn.edu.utc.rag.dto.response.administration.RoleResponse;
import vn.edu.utc.rag.dto.response.common.IdResponse;
import vn.edu.utc.rag.exception.ApiException;
import vn.edu.utc.rag.mapper.administration.AccountMapper;
import vn.edu.utc.rag.persistence.entity.*;
import vn.edu.utc.rag.persistence.repository.*;
import vn.edu.utc.rag.persistence.repository.query.AdminQueryRepository;
import vn.edu.utc.rag.service.audit.AuditService;

@Service
@Transactional
public class AdminService {
  private final Permissions permissions;
  private final PageRequestFactory pages;
  private final AdminQueryRepository queries;
  private final AuditService audit;
  private final UsersRepository users;
  private final RoleAssignmentsRepository assignments;
  private final AccountMapper mapper;

  public AdminService(
      Permissions permissions,
      PageRequestFactory pages,
      AdminQueryRepository queries,
      AuditService audit,
      UsersRepository users,
      RoleAssignmentsRepository assignments,
      AccountMapper mapper) {
    this.permissions = permissions;
    this.pages = pages;
    this.queries = queries;
    this.audit = audit;
    this.users = users;
    this.assignments = assignments;
    this.mapper = mapper;
  }

  public Object accounts(HttpServletRequest req) {
    permissions.check(req, Permission.ACCOUNT_READ);
    return queries.findPageForAccounts(Map.of(), pages.request(req));
  }

  public AccountResponse account(UUID id, HttpServletRequest req) {
    permissions.check(req, Permission.ACCOUNT_READ);
    return mapper.account(users.findById(id).orElseThrow(ApiException::missing));
  }

  private void lock() {
    queries.applyUsersForLock(Map.of());
  }

  private UsersEntity lockedUser(UUID id) {
    return users.findLockedById(id).orElseThrow(ApiException::missing);
  }

  private void invariant() {
    users.flush();
    if (users.countActiveAdministrators() == 0)
      throw ApiException.conflict("At least one active ADMIN must remain.");
  }

  public AccountResponse status(UUID id, Map<String, Object> body, HttpServletRequest req) {
    UUID actor = permissions.check(req, Permission.ACCOUNT_MANAGE);
    Input.only(body, "status");
    String status = Input.text(body, "status");
    if (!Set.of("ACTIVE", "LOCKED").contains(status))
      throw ApiException.invalid("Unknown account status.");
    lock();
    var user = lockedUser(id);
    user.setStatus(status);
    user.setAuthEpoch(user.getAuthEpoch() + 1);
    invariant();
    audit.record(actor, "ACCOUNT_STATUS", "users", id, body);
    return mapper.account(user);
  }

  public Object roles(UUID id, HttpServletRequest req) {
    account(id, req);
    return queries.findPageForRoles(Map.of("u", id), pages.request(req));
  }

  public RoleResponse role(long id, HttpServletRequest req) {
    permissions.check(req, Permission.ACCOUNT_READ);
    return assignments.findDetailsById(id).orElseThrow(ApiException::missing);
  }

  public IdResponse grant(UUID id, Map<String, Object> body, HttpServletRequest req) {
    UUID actor = permissions.check(req, Permission.ROLE_ASSIGNMENT_MANAGE);
    Input.only(body, "role_code");
    String role = Input.text(body, "role_code");
    if (!assignments.roleExists(role)) throw ApiException.invalid("Unknown role.");
    lock();
    var user = lockedUser(id);
    if (assignments.existsByUserIdAndRoleCode(id, role))
      throw ApiException.conflict("This role is already assigned.");
    var assignment = new RoleAssignmentsEntity();
    assignment.setUserId(id);
    assignment.setRoleCode(role);
    assignment.setAssignedAt(Instant.now());
    assignments.saveAndFlush(assignment);
    user.setAuthEpoch(user.getAuthEpoch() + 1);
    audit.record(actor, "GRANT_ROLE", "users", id, body);
    return mapper.roleId(assignment);
  }

  public void revoke(long id, HttpServletRequest req) {
    UUID actor = permissions.check(req, Permission.ROLE_ASSIGNMENT_MANAGE);
    lock();
    var assignment = assignments.findLockedById(id).orElseThrow(ApiException::missing);
    UUID userId = assignment.getUserId();
    assignments.delete(assignment);
    assignments.flush();
    var user = users.findById(userId).orElseThrow(ApiException::missing);
    user.setAuthEpoch(user.getAuthEpoch() + 1);
    invariant();
    audit.record(actor, "REVOKE_ROLE", "role_assignments", id, Map.of());
  }
}
