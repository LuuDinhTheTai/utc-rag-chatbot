package vn.edu.utc.rag.persistence.repository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.ChatFeedbackEntriesEntity;

public interface ChatFeedbackEntriesRepository
    extends JpaRepository<ChatFeedbackEntriesEntity, UUID> {}
