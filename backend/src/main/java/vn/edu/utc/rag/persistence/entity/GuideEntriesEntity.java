package vn.edu.utc.rag.persistence.entity;

import jakarta.persistence.*;
import java.util.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "guide_entries")
public class GuideEntriesEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "guide_version_id", columnDefinition = "bigint")
  private Long guideVersionId;

  @Column(name = "position", columnDefinition = "smallint")
  private Short position;

  @Column(name = "entry_type", columnDefinition = "text")
  private String entryType;

  @Column(name = "label", columnDefinition = "text")
  private String label;

  @Column(name = "instructions", columnDefinition = "text")
  private String instructions;

  @Column(name = "link_url", columnDefinition = "text")
  private String linkUrl;

  @Column(name = "is_required", columnDefinition = "boolean")
  private Boolean isRequired;
}
