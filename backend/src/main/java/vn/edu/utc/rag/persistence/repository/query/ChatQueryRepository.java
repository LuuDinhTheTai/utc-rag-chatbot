package vn.edu.utc.rag.persistence.repository.query;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.utc.rag.persistence.internal.NativeSqlExecutor;
import vn.edu.utc.rag.persistence.query.QueryPage;
import vn.edu.utc.rag.persistence.query.QueryPages;

@Repository
@Transactional
public class ChatQueryRepository {

  private final NativeSqlExecutor query;

  public ChatQueryRepository(NativeSqlExecutor query, QueryPages queryPages) {
    this.query = query;
    this.queryPages = queryPages;
  }

  public List<Map<String, Object>> findRecentMessagesForSend(UUID conversationId, int limit) {
    return query.list(
        "SELECT author_type, body FROM ("
            + "SELECT position, author_type, body FROM messages WHERE conversation_id=:c"
            + " ORDER BY position DESC LIMIT :limit"
            + ") recent ORDER BY position ASC",
        Map.of("c", conversationId, "limit", limit));
  }

  public List<Map<String, Object>> findDocumentChunksForSend(Map<String, ?> parameters) {
    Map<String, Object> args = new HashMap<>();
    args.put("v", parameters.get("v"));
    args.put("lex", Objects.toString(parameters.get("lex"), ""));
    args.put("code1", Objects.toString(parameters.get("code1"), ""));
    args.put("code2", Objects.toString(parameters.get("code2"), ""));
    args.put("campus", Objects.toString(parameters.get("campus"), ""));
    args.put("year", parameters.get("year") instanceof Number n ? n.intValue() : 0);
    return findHybridDocumentChunksForSend(args);
  }

  public List<Map<String, Object>> findHybridDocumentChunksForSend(Map<String, ?> parameters) {
    return query.list(
        """
        WITH params AS (
            SELECT
                CAST(:v AS vector) AS q_vec,
                CASE
                    WHEN length(trim(CAST(:lex AS text))) > 0
                    THEN websearch_to_tsquery('simple', public.immutable_unaccent(CAST(:lex AS text)))
                    ELSE NULL
                END AS q_ts,
                NULLIF(trim(CAST(:code1 AS text)), '') AS code1,
                NULLIF(trim(CAST(:code2 AS text)), '') AS code2,
                NULLIF(trim(CAST(:campus AS text)), '') AS want_campus,
                CASE WHEN CAST(:year AS integer) > 0 THEN CAST(:year AS integer) ELSE NULL END AS want_year
        ),
        sem_pool AS (
            SELECT
                ch.id,
                (ch.embedding <=> p.q_vec) AS sem_dist,
                ROW_NUMBER() OVER (ORDER BY ch.embedding <=> p.q_vec ASC, ch.id ASC) AS sem_pos
            FROM document_chunks ch
            JOIN document_revisions r ON r.id = ch.revision_id
            CROSS JOIN params p
            WHERE r.status = 'PUBLISHED'
              AND r.source_verified
              AND r.revoked_at IS NULL
              AND (ch.embedding <=> p.q_vec) < 0.72
            ORDER BY ch.embedding <=> p.q_vec ASC, ch.id ASC
            LIMIT 20
        ),
        lex_hits AS (
            SELECT
                ch.id,
                CASE
                    WHEN p.q_ts IS NOT NULL THEN
                        ts_rank_cd(
                            setweight(to_tsvector('simple', public.immutable_unaccent(coalesce(r.title, ''))), 'A')
                            || setweight(to_tsvector('simple', public.immutable_unaccent(ch.body)), 'B'),
                            p.q_ts
                        )
                    ELSE 0.0
                END AS lex_rank_raw,
                (
                    CASE
                        WHEN p.code1 IS NOT NULL AND (
                            public.immutable_unaccent(ch.body) ~* ('\\y' || public.immutable_unaccent(p.code1) || '\\y')
                            OR public.immutable_unaccent(r.title) ~* ('\\y' || public.immutable_unaccent(p.code1) || '\\y')
                        ) THEN 1 ELSE 0
                    END
                    + CASE
                        WHEN p.code2 IS NOT NULL AND (
                            public.immutable_unaccent(ch.body) ~* ('\\y' || public.immutable_unaccent(p.code2) || '\\y')
                            OR public.immutable_unaccent(r.title) ~* ('\\y' || public.immutable_unaccent(p.code2) || '\\y')
                        ) THEN 1 ELSE 0
                    END
                ) AS code_hits,
                (ch.embedding <=> p.q_vec) AS sem_dist
            FROM document_chunks ch
            JOIN document_revisions r ON r.id = ch.revision_id
            CROSS JOIN params p
            WHERE r.status = 'PUBLISHED'
              AND r.source_verified
              AND r.revoked_at IS NULL
              AND (
                  (p.q_ts IS NOT NULL AND (
                      to_tsvector('simple', public.immutable_unaccent(ch.body)) @@ p.q_ts
                      OR to_tsvector('simple', public.immutable_unaccent(r.title)) @@ p.q_ts
                  ))
                  OR (p.code1 IS NOT NULL AND (
                      public.immutable_unaccent(ch.body) ~* ('\\y' || public.immutable_unaccent(p.code1) || '\\y')
                      OR public.immutable_unaccent(r.title) ~* ('\\y' || public.immutable_unaccent(p.code1) || '\\y')
                  ))
                  OR (p.code2 IS NOT NULL AND (
                      public.immutable_unaccent(ch.body) ~* ('\\y' || public.immutable_unaccent(p.code2) || '\\y')
                      OR public.immutable_unaccent(r.title) ~* ('\\y' || public.immutable_unaccent(p.code2) || '\\y')
                  ))
              )
        ),
        lex_pool AS (
            SELECT
                id,
                lex_rank_raw,
                code_hits,
                ROW_NUMBER() OVER (ORDER BY (code_hits * 2.0 + lex_rank_raw) DESC, sem_dist ASC, id ASC) AS lex_pos
            FROM lex_hits
            ORDER BY (code_hits * 2.0 + lex_rank_raw) DESC, sem_dist ASC, id ASC
            LIMIT 20
        ),
        candidate_ids AS (
            SELECT id FROM sem_pool
            UNION
            SELECT id FROM lex_pool
        ),
        fused AS (
            SELECT
                ch.id,
                ch.revision_id,
                left(ch.body, 1800) AS body,
                ch.locator,
                r.title,
                r.official_url,
                r.admission_year,
                c.code AS campus_code,
                COALESCE(s.sem_dist, ch.embedding <=> p.q_vec) AS sem_dist,
                COALESCE(l.lex_rank_raw, 0.0) AS lex_rank_raw,
                COALESCE(l.code_hits, 0) AS code_hits,
                (
                    COALESCE(1.0 / (60.0 + s.sem_pos), 0.0)
                    + COALESCE(1.15 / (60.0 + l.lex_pos), 0.0)
                    + (COALESCE(l.code_hits, 0) * 0.025)
                    + CASE
                        WHEN p.want_campus IS NOT NULL AND c.code = p.want_campus THEN 0.012
                        WHEN p.want_campus IS NOT NULL AND c.code IS NOT NULL AND c.code <> p.want_campus THEN -0.010
                        ELSE 0.0
                      END
                    + CASE
                        WHEN p.want_year IS NOT NULL AND r.admission_year = p.want_year THEN 0.012
                        WHEN p.want_year IS NOT NULL AND r.admission_year IS NOT NULL AND r.admission_year <> p.want_year THEN -0.008
                        WHEN p.want_year IS NULL AND r.admission_year IS NOT NULL THEN GREATEST(0, r.admission_year - 2022) * 0.001
                        ELSE 0.0
                      END
                ) AS total_score
            FROM candidate_ids cid
            JOIN document_chunks ch ON ch.id = cid.id
            JOIN document_revisions r ON r.id = ch.revision_id
            LEFT JOIN campuses c ON c.id = r.campus_id
            CROSS JOIN params p
            LEFT JOIN sem_pool s ON s.id = cid.id
            LEFT JOIN lex_pool l ON l.id = cid.id
            WHERE (
                COALESCE(s.sem_dist, ch.embedding <=> p.q_vec) < 0.60
                OR (
                    COALESCE(s.sem_dist, ch.embedding <=> p.q_vec) < 0.72
                    AND (COALESCE(l.lex_rank_raw, 0.0) > 0.05 OR COALESCE(l.code_hits, 0) > 0)
                )
                OR COALESCE(l.code_hits, 0) > 0
            )
        ),
        diversified AS (
            SELECT
                id,
                revision_id,
                body,
                locator,
                title,
                official_url,
                admission_year,
                campus_code,
                total_score,
                sem_dist,
                ROW_NUMBER() OVER (
                    PARTITION BY revision_id
                    ORDER BY total_score DESC, sem_dist ASC, id ASC
                ) AS doc_rank
            FROM fused
        )
        SELECT id, revision_id, body, locator, title, official_url, admission_year, campus_code
        FROM diversified
        WHERE doc_rank <= 2
        ORDER BY total_score DESC, sem_dist ASC, id ASC
        LIMIT 5
        """,
        parameters);
  }

  public int applyChatFeedbackEntriesForFeedback(Map<String, ?> parameters) {
    return query.update(
        "INSERT INTO chat_feedback_entries(answer_id,message_id,is_helpful,comment_text,created_at)"
            + " VALUES(:id,:id,:helpful,:comment,now()) ON CONFLICT(answer_id) DO UPDATE SET"
            + " is_helpful=excluded.is_helpful,comment_text=excluded.comment_text",
        parameters);
  }

  private final QueryPages queryPages;

  public Map<String, Object> findPageForHistory(Map<String, ?> input, QueryPage req) {
    Map<String, Object> parameters = new HashMap<>(input);
    String filter = "";
    if (req.getParameter("q") != null) {
      filter =
          " AND (display_title ILIKE :q OR EXISTS(SELECT 1 FROM messages m WHERE"
              + " m.conversation_id=c.id AND m.body ILIKE :q))";
      parameters.put("q", "%" + req.getParameter("q") + "%");
    }
    return queryPages.page(
        "SELECT id,display_title,created_at,updated_at FROM conversations c WHERE owner_user_id=:u"
            + filter,
        parameters,
        req,
        "updated_at:timestamptz:desc",
        "id:uuid:desc");
  }

  public Map<String, Object> findPageForMessages(Map<String, ?> input, QueryPage req) {
    Map<String, Object> parameters = new HashMap<>(input);
    return queryPages.page(
        "SELECT id,position FROM messages WHERE conversation_id=:id",
        parameters,
        req,
        "position:integer:asc",
        "id:uuid:asc");
  }
}
