package vn.edu.utc.rag.service.chat;

/**
 * High-level conversational intent for incoming user messages.
 *
 * <p>Purely social/meta-bot intents are handled directly without invoking Ollama or Hybrid Search.
 * All admissions, academic, mixed, or uncertain messages route to {@link #KNOWLEDGE_QUERY}.
 */
public enum ConversationIntent {
  GREETING,
  THANKS,
  GOODBYE,
  BOT_IDENTITY,
  BOT_CAPABILITIES,
  KNOWLEDGE_QUERY;

  public boolean isConversational() {
    return this != KNOWLEDGE_QUERY;
  }
}

