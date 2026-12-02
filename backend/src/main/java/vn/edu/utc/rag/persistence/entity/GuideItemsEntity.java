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
@Table(name = "guide_items")
public class GuideItemsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "campus_id", columnDefinition = "smallint")
  private Short campusId;

  @Column(name = "admission_year", columnDefinition = "smallint")
  private Short admissionYear;

  @Column(name = "cycle_id", columnDefinition = "bigint")
  private Long cycleId;

  @Column(name = "method_id", columnDefinition = "smallint")
  private Short methodId;

  @Column(name = "guide_type", columnDefinition = "text")
  private String guideType;

  @Column(name = "audience_code", columnDefinition = "text")
  private String audienceCode;

  @Column(name = "guide_slug", columnDefinition = "text")
  private String guideSlug;

  @Column(name = "publication_version", columnDefinition = "bigint")
  private Long publicationVersion = 0L;
}
