package vn.edu.utc.rag.controller.editorial;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import vn.edu.utc.rag.common.http.EntityTags;
import vn.edu.utc.rag.configuration.security.Permission;
import vn.edu.utc.rag.configuration.validation.Input;
import vn.edu.utc.rag.dto.request.common.PublicationRequest;
import vn.edu.utc.rag.dto.request.editorial.CreateEditorialItemRequest;
import vn.edu.utc.rag.dto.request.editorial.EditorialDraftRequest;
import vn.edu.utc.rag.service.editorial.EditorialService;

@RestController
@RequestMapping(
    "/api/v1/editorial/{kind:admission-cycles|program-offerings|guide-items|financial-policies|score-rules}")
public class EditorialController {

  private final EditorialService service;

  public EditorialController(EditorialService service) {
    this.service = service;
  }

  @GetMapping
  Object list(@PathVariable String kind, HttpServletRequest req) {
    return service.list(kind, req);
  }

  @PostMapping
  ResponseEntity<?> create(
      @PathVariable String kind,
      @RequestBody CreateEditorialItemRequest body,
      HttpServletRequest req) {
    var r = service.create(kind, body.toMap(), req);
    return ResponseEntity.created(URI.create(req.getRequestURI() + "/" + r.get("id"))).body(r);
  }

  @GetMapping("/{id}")
  Object item(@PathVariable String kind, @PathVariable String id, HttpServletRequest req) {
    return service.item(kind, Input.id(id), req, false, Permission.EDITORIAL_READ);
  }

  @GetMapping("/{id}/versions")
  Object versions(@PathVariable String kind, @PathVariable String id, HttpServletRequest req) {
    return service.versions(kind, Input.id(id), req);
  }

  @PostMapping("/{id}/versions")
  ResponseEntity<?> draft(
      @PathVariable String kind,
      @PathVariable String id,
      @RequestBody EditorialDraftRequest body,
      HttpServletRequest req) {
    var r = service.save(kind, Input.id(id), null, null, body.toMap(), req);
    return ResponseEntity.created(URI.create(req.getRequestURI() + "/" + r.get("id")))
        .eTag(EntityTags.etag(r.get("lock_version"), "version"))
        .body(r);
  }

  @GetMapping("/{id}/versions/{version}")
  ResponseEntity<?> version(
      @PathVariable String kind,
      @PathVariable String id,
      @PathVariable String version,
      HttpServletRequest req) {
    var r = service.version(kind, Input.id(id), Input.id(version), req);
    return ResponseEntity.ok().eTag(EntityTags.etag(r.get("lock_version"), "version")).body(r);
  }

  @PutMapping("/{id}/versions/{version}")
  ResponseEntity<?> save(
      @PathVariable String kind,
      @PathVariable String id,
      @PathVariable String version,
      @RequestHeader(value = "If-Match", required = false) String expected,
      @RequestBody EditorialDraftRequest body,
      HttpServletRequest req) {
    var r = service.save(kind, Input.id(id), Input.id(version), expected, body.toMap(), req);
    return ResponseEntity.ok().eTag(EntityTags.etag(r.get("lock_version"), "version")).body(r);
  }

  @GetMapping("/{id}/publication")
  ResponseEntity<?> publication(
      @PathVariable String kind, @PathVariable String id, HttpServletRequest req) {
    return publicationResponse(service.publication(kind, Input.id(id), req));
  }

  @PutMapping("/{id}/publication")
  ResponseEntity<?> publish(
      @PathVariable String kind,
      @PathVariable String id,
      @RequestHeader(value = "If-Match", required = false) String expected,
      @RequestBody PublicationRequest body,
      HttpServletRequest req) {
    return publicationResponse(service.publish(kind, Input.id(id), expected, body.toMap(), req));
  }

  private ResponseEntity<?> publicationResponse(Map<String, Object> row) {
    Object etag = row.remove("publication_version");
    return ResponseEntity.ok().eTag(EntityTags.etag(etag, "publication")).body(row);
  }
}
