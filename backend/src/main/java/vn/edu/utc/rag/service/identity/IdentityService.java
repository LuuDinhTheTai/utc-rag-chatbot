package vn.edu.utc.rag.service.identity;

import jakarta.servlet.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.utc.rag.configuration.security.Access;
import vn.edu.utc.rag.configuration.security.RateLimits;
import vn.edu.utc.rag.configuration.validation.Input;
import vn.edu.utc.rag.exception.ApiException;
import vn.edu.utc.rag.mapper.common.EntityMapper;
import vn.edu.utc.rag.persistence.entity.RoleAssignmentsEntity;
import vn.edu.utc.rag.persistence.entity.UsersEntity;
import vn.edu.utc.rag.persistence.repository.RoleAssignmentsRepository;
import vn.edu.utc.rag.persistence.repository.UsersRepository;

@Service
public class IdentityService {

  private final UsersRepository users;

  private final RoleAssignmentsRepository roles;

  private final Access access;

  private final PasswordEncoder encoder;

  private final RateLimits limits;

  private final CsrfTokenRepository csrf;

  private final String dummy;

  public IdentityService(
      Access access,
      PasswordEncoder encoder,
      RateLimits limits,
      CsrfTokenRepository csrf,
      UsersRepository users,
      RoleAssignmentsRepository roles,
      EntityMapper views) {
    this.users = users;
    this.roles = roles;
    this.access = access;
    this.encoder = encoder;
    this.limits = limits;
    this.csrf = csrf;
    dummy = encoder.encode(UUID.randomUUID().toString());
    this.views = views;
  }

  @Transactional
  public Map<String, Object> authenticate(
      Map<String, Object> body, boolean register, HttpServletRequest req, HttpServletResponse res) {
    Input.only(body, "email", "password");
    String email = Input.text(body, "email").strip().toLowerCase(Locale.ROOT),
        password = Input.text(body, "password");
    if (email.length() > 254
        || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
        || password.length() < 8
        || password.getBytes(StandardCharsets.UTF_8).length > 72)
      throw ApiException.invalid("Invalid credentials format.");
    String accountKey = "login:account:" + Access.hash(email),
        ipKey = "login:ip:" + req.getRemoteAddr();
    limits.check(accountKey, 5, Duration.ofMinutes(15), false);
    limits.check(ipKey, 5, Duration.ofMinutes(15), false);
    Map<String, Object> account;
    if (register) {
      limits.hit("register:" + req.getRemoteAddr(), 5, Duration.ofMinutes(15));
      var user = new UsersEntity();
      user.setEmail(email);
      user.setPasswordHash(encoder.encode(password));
      user.setStatus("ACTIVE");
      user.setAuthEpoch(0);
      user.setCreatedAt(Instant.now());
      users.saveAndFlush(user);
      var role = new RoleAssignmentsEntity();
      role.setUserId(user.getId());
      role.setRoleCode("STUDENT");
      role.setAssignedAt(Instant.now());
      roles.saveAndFlush(role);
      account = Map.of("id", user.getId().toString(), "auth_epoch", user.getAuthEpoch());
    } else {
      var existing = users.findByEmail(email);
      boolean matches =
          encoder.matches(password, existing.map(u -> u.getPasswordHash()).orElse(dummy));
      if (!matches || existing.isEmpty() || !"ACTIVE".equals(existing.get().getStatus())) {
        limits.hit(accountKey, 5, Duration.ofMinutes(15));
        limits.hit(ipKey, 5, Duration.ofMinutes(15));
        throw new ApiException(401, "UNAUTHENTICATED", "Invalid email or password.");
      }
      var user = existing.get();
      account = Map.of("id", user.getId().toString(), "auth_epoch", user.getAuthEpoch());
    }
    var session = req.getSession();
    req.changeSessionId();
    session.setAttribute(
        "account",
        new Access.Account(
            UUID.fromString(account.get("id").toString()),
            ((Number) account.get("auth_epoch")).intValue()));
    csrf.saveToken(null, req, res);
    return me(req);
  }

  public Map<String, Object> me(HttpServletRequest req) {
    UUID id = access.requireUser(req);
    var row =
        views.project(
            users.findById(id).orElseThrow(ApiException::missing), "id,email,status,created_at");
    row.put("roles", roles.findRolesForUser(id));
    row.put(
        "permissions",
        roles.findPermissionsForUser(id).stream()
            .map(code -> Map.of("permission_code", code))
            .toList());
    return row;
  }

  private final EntityMapper views;
}
