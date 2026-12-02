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
@Table(name = "knowledge_documents")
public class KnowledgeDocumentsEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "canonical_url", columnDefinition = "text")
  private String canonicalUrl;

  @Column(name = "crawl_source_id", columnDefinition = "bigint")
  private Long crawlSourceId;

  @Column(name = "publication_version", columnDefinition = "bigint")
  private Long publicationVersion = 0L;
}
