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
@Table(name = "message_citations")
@IdClass(MessageCitationsEntityId.class)
public class MessageCitationsEntity {

  @Id
  @Column(name = "message_id", columnDefinition = "uuid")
  private UUID messageId;

  @Id
  @Column(name = "position", columnDefinition = "smallint")
  private Short position;

  @Column(name = "chunk_id", columnDefinition = "bigint")
  private Long chunkId;

  @Column(name = "source_title", columnDefinition = "text")
  private String sourceTitle;

  @Column(name = "source_url", columnDefinition = "text")
  private String sourceUrl;

  @Column(name = "source_year", columnDefinition = "smallint")
  private Short sourceYear;

  @Column(name = "locator", columnDefinition = "text")
  private String locator;
}
