package vn.edu.utc.rag.controller.identity;

import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;
import vn.edu.utc.rag.configuration.security.Access;
import vn.edu.utc.rag.dto.request.identity.AuthenticationRequest;
import vn.edu.utc.rag.service.identity.IdentityService;

@RestController
@RequestMapping("/api/v1")
public class IdentityController {

  private final IdentityService service;

  private final Access access;

  private final CsrfTokenRepository csrf;

  public IdentityController(IdentityService service, Access access, CsrfTokenRepository csrf) {
    this.service = service;
    this.access = access;
    this.csrf = csrf;
  }

  @GetMapping("/auth/csrf")
  Map<String, Object> csrf(CsrfToken token, HttpServletRequest req) {
    access.user(req);
    access.guest(req, true);
    return Map.of("token", token.getToken(), "header_name", token.getHeaderName());
  }

  @PostMapping("/auth/accounts")
  ResponseEntity<?> register(
      @RequestBody AuthenticationRequest body, HttpServletRequest req, HttpServletResponse res) {
    return ResponseEntity.status(201).body(service.authenticate(body.toMap(), true, req, res));
  }

  @PostMapping("/auth/sessions")
  Map<String, Object> login(
      @RequestBody AuthenticationRequest body, HttpServletRequest req, HttpServletResponse res) {
    return service.authenticate(body.toMap(), false, req, res);
  }

  @DeleteMapping("/auth/sessions/current")
  ResponseEntity<?> logout(HttpServletRequest req, HttpServletResponse res) {
    access.requireUser(req);
    csrf.saveToken(null, req, res);
    req.getSession().invalidate();
    var c = new Cookie("UTC_SESSION", "");
    c.setPath("/");
    c.setHttpOnly(true);
    c.setMaxAge(0);
    res.addCookie(c);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/me")
  Map<String, Object> me(HttpServletRequest req) {
    return service.me(req);
  }
}
