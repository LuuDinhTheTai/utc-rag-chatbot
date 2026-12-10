package vn.edu.utc.rag.service.ingestion;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.utc.rag.configuration.security.Permission;
import vn.edu.utc.rag.configuration.security.Permissions;
import vn.edu.utc.rag.configuration.validation.EditorialInput;
import vn.edu.utc.rag.configuration.validation.Input;
import vn.edu.utc.rag.exception.ApiException;
import vn.edu.utc.rag.mapper.common.EntityMapper;
import vn.edu.utc.rag.mapper.editorial.EditorialMapper;
import vn.edu.utc.rag.persistence.repository.ProgramsRepository;
import vn.edu.utc.rag.service.audit.AuditService;

@Service()
@Transactional()
public class ProgramService {

  private final Permissions permissions;

  private final EditorialInput write;

  public ProgramService(
      Permissions permissions,
      EditorialInput write,
      AuditService audit,
      EditorialMapper editorialMapper,
      EntityMapper views,
      ProgramsRepository programsJpa) {
    this.permissions = permissions;
    this.write = write;
    this.audit = audit;
    this.editorialMapper = editorialMapper;
    this.views = views;
    this.programsJpa = programsJpa;
  }

  @Transactional
  public Map<String, Object> program(Map<String, Object> b, HttpServletRequest req) {
    var actor = permissions.check(req, Permission.PROGRAM_WRITE);
    Input.only(b, "field_id", "parent_program_id", "code", "name");
    var row = createProgram(write.fields(b, "field_id,code,name", "parent_program_id"));
    audit.record(actor, "CREATE", "programs", row.get("id"), Map.of());
    return row;
  }

  public Object program(String id, HttpServletRequest req) {
    permissions.check(req, Permission.PROGRAM_READ);
    return findProgramsForProgram(Map.of("id", Input.id(id)));
  }

  private final AuditService audit;

  private Map<String, Object> createProgram(Map<String, Object> fields) {
    return views.of(programsJpa.saveAndFlush(editorialMapper.toPrograms(fields)));
  }

  private final EditorialMapper editorialMapper;

  private Map<String, Object> findProgramsForProgram(Map<String, ?> parameters) {
    var result = programsJpa.findById((Long) views.value(parameters, "id", Long.class));
    return result.map(e -> views.project(e, "*")).orElseThrow(ApiException::missing);
  }

  private final EntityMapper views;

  private final ProgramsRepository programsJpa;
}
