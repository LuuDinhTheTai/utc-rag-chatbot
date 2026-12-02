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
@Table(name = "schedule_events")
public class ScheduleEventsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "cycle_version_id", columnDefinition = "bigint")
  private Long cycleVersionId;

  @Column(name = "guide_version_id", columnDefinition = "bigint")
  private Long guideVersionId;

  @Column(name = "title", columnDefinition = "text")
  private String title;

  @Column(name = "starts_at", columnDefinition = "timestamptz")
  private Instant startsAt;

  @Column(name = "ends_at", columnDefinition = "timestamptz")
  private Instant endsAt;

  @Column(name = "location", columnDefinition = "text")
  private String location;

  @Column(name = "notes", columnDefinition = "text")
  private String notes;
}
