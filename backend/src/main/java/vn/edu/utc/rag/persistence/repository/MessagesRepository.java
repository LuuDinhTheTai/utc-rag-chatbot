package vn.edu.utc.rag.persistence.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.utc.rag.persistence.entity.MessagesEntity;

public interface MessagesRepository extends JpaRepository<MessagesEntity, UUID> {

  List<MessagesEntity> findAllByReplyToId(UUID id);

  @Query("SELECT coalesce(max(e.position),0)+1 FROM MessagesEntity e WHERE e.conversationId=:c")
  Integer nextMessagePosition(@Param("c") UUID c);

  // Delete the reply graph in one statement: per-entity deletes can violate reply_to_id.
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from MessagesEntity e where e.conversationId=:conversationId")
  int deleteByConversationId(@Param("conversationId") UUID id);

  Optional<MessagesEntity> findByIdAndConversationId(UUID id, UUID c);

  Optional<MessagesEntity> findByIdAndConversationIdAndAuthorType(
      UUID id, UUID c, String authorTypeValue);
}
