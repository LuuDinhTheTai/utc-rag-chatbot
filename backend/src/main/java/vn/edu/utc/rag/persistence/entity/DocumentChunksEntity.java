package vn.edu.utc.rag.persistence.entity;

import jakarta.persistence.*;
import java.util.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Array;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "document_chunks")
public class DocumentChunksEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id", columnDefinition = "bigint")
  private Long id;

  @Column(name = "revision_id", columnDefinition = "bigint")
  private Long revisionId;

  @Column(name = "position", columnDefinition = "integer")
  private Integer position;

  @Column(name = "body", columnDefinition = "text")
  private String body;

  @Column(name = "locator", columnDefinition = "text")
  private String locator;

  @JdbcTypeCode(SqlTypes.VECTOR)
  @Array(length = 768)
  @Column(name = "embedding", columnDefinition = "vector(768)")
  private float[] embedding;
}
