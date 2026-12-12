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


  public IdentityController(IdentityService service, Access access) {
    this.service = service;
    this.access = access;
  }

  @GetMapping("/auth/csrf")
  Map<String, Object> csrf(CsrfToken token, HttpServletRequest req) {
    access.user(req);
    access.guest(req, true);
    return Map.of("token", token.getToken(), "header_name", token.getHeaderName());
  }

  @PostMapping("/auth/accounts")
  ResponseEntity<?> register(
      @RequestBody AuthenticationRequest body, HttpServletRequest req) {
    return ResponseEntity.status(201).body(service.authenticate(body.toMap(), true, req));
  }

  @PostMapping("/auth/sessions")
  Map<String, Object> login(
      @RequestBody AuthenticationRequest body, HttpServletRequest req) {
    return service.authenticate(body.toMap(), false, req);
  }

  @DeleteMapping("/auth/sessions/current")
  ResponseEntity<?> logout(HttpServletRequest req) {
    service.logout(req);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/me")
  Map<String, Object> me(HttpServletRequest req) {
    return service.me(req);
  }
}
