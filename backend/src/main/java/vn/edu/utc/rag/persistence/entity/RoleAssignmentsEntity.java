package vn.edu.utc.rag.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "role_assignments")
public class RoleAssignmentsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "user_id", columnDefinition = "uuid")
  private UUID userId;

  @Column(name = "role_code", columnDefinition = "text")
  private String roleCode;

  @Column(name = "campus_id", columnDefinition = "smallint")
  private Short campusId;

  @Column(name = "assigned_at", columnDefinition = "timestamptz")
  private Instant assignedAt;
}
