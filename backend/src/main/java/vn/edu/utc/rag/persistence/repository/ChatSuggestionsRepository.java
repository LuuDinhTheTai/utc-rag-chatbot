package vn.edu.utc.rag.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.utc.rag.persistence.entity.ChatSuggestionsEntity;

public interface ChatSuggestionsRepository extends JpaRepository<ChatSuggestionsEntity, Long> {}
