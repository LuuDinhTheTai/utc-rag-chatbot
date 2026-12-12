"""Uploaded PDF revision indexer with lease-based claiming and token fencing.

Processes ``document_revisions`` created by the backend PDF upload endpoint
(``POST /api/v1/editorial/document-revisions``), where:
- ``status = 'INDEXING'``
- ``crawl_job_id IS NULL``
- ``storage_key IS NOT NULL`` (filename inside shared read-only ``UPLOAD_DIRECTORY``)

Lifecycle:
1. Atomically claims one runnable revision via ``FOR UPDATE SKIP LOCKED``, setting
   ``indexing_claim_token``, ``indexing_lease_until``, and incrementing
   ``indexing_attempts``.
2. Reads the PDF from ``UPLOAD_DIRECTORY`` (strictly guarded against path
   traversal), extracts text with ``[Page N]`` provenance markers, chunks with
   ``locator`` metadata, and embeds via Ollama **outside** any DB transaction.
3. In a short fenced transaction, verifies ownership (claim token + unexpired
   lease + status ``INDEXING``), writes ``document_chunks`` (with ``locator``),
   verifies contiguous integrity, and transitions ``INDEXING -> PENDING`` so a
   ``LECTURER`` reviewer can verify and publish it via the staff workspace.
4. Permanent failures (missing file, corrupted/encrypted PDF, image-only PDF with
   no extractable text, incompatible embedding model, or exhausted attempts)
   clean up partial chunks and transition ``INDEXING -> FAILED`` with a sanitized
   ``indexing_error`` so the UI stops polling and surfaces the failure clearly.
"""

import logging
import uuid
from pathlib import Path
from typing import Any, Dict, Optional

from .chunker import Chunker
from .database import Database
from .embedder import OllamaEmbedder
from .exceptions import (
    ChunkCountMismatchError,
    ClaimTokenMismatchError,
    ContentTooLargeError,
    DatabaseError,
    EmbeddingError,
    EmptyContentError,
    JobStateError,
    LeaseExpiredError,
    OwnershipLostError,
    ParsingError,
    ShutdownRequested,
    UnsupportedContentTypeError,
    ValidationError,
)
from .extractors.pdf import PDFExtractor
from .job_context import JobContext
from .job_manager import RetryPolicy, sanitize_error_message

logger = logging.getLogger(__name__)


class UploadRevisionIndexer:
    """Claims and indexes staff-uploaded PDF document revisions."""

    def __init__(
        self,
        database: Database,
        embedder: OllamaEmbedder,
        embedding_model: str,
        upload_directory: str = "/app/uploads",
        *,
        pdf_extractor: Optional[PDFExtractor] = None,
        chunker: Optional[Chunker] = None,
        lease_duration_seconds: int = 600,
        retry_policy: Optional[RetryPolicy] = None,
    ):
        if lease_duration_seconds <= 0:
            raise ValueError("lease_duration_seconds must be > 0")
        self.db = database
        self.embedder = embedder
        self.embedding_model = embedding_model
        self.upload_directory = Path(upload_directory).resolve()
        self.pdf_extractor = pdf_extractor or PDFExtractor()
        self.chunker = chunker or Chunker()
        self.lease_duration_seconds = int(lease_duration_seconds)
        self.retry_policy = retry_policy or RetryPolicy()

    @property
    def _lease_interval(self) -> str:
        return f"{self.lease_duration_seconds} seconds"

    def _resolve_upload_path(self, storage_key: str) -> Path:
        """Resolve ``storage_key`` safely inside ``self.upload_directory``."""
        if not storage_key or not isinstance(storage_key, str):
            raise ValidationError("Upload revision has empty storage_key")
        cleaned = storage_key.strip()
        if (
            not cleaned
            or "/" in cleaned
            or "\\" in cleaned
            or ".." in cleaned
            or Path(cleaned).name != cleaned
        ):
            raise ValidationError(f"Unsafe upload storage_key: {storage_key!r}")

        candidate = (self.upload_directory / cleaned).resolve()
        try:
            candidate.relative_to(self.upload_directory)
        except ValueError as e:
            raise ValidationError(f"Upload storage_key escapes upload directory: {storage_key!r}") from e
        return candidate

    @staticmethod
    def _diagnose(cur, revision_id: int, claim_token: uuid.UUID, action: str) -> None:
        cur.execute(
            """
            SELECT status, indexing_claim_token, indexing_lease_until, clock_timestamp() AS db_now
            FROM document_revisions
            WHERE id = %(rev_id)s
            """,
            {"rev_id": revision_id},
        )
        state = cur.fetchone()
        if not state:
            raise DatabaseError(f"Cannot {action} upload revision {revision_id}: revision not found")
        if state["indexing_claim_token"] != claim_token:
            raise ClaimTokenMismatchError(
                f"Cannot {action} upload revision {revision_id}: claim token mismatch"
            )
        if state["status"] != "INDEXING":
            raise JobStateError(
                f"Cannot {action} upload revision {revision_id}: status is {state['status']}"
            )
        if state["indexing_lease_until"] is None or state["indexing_lease_until"] <= state["db_now"]:
            raise LeaseExpiredError(
                f"Cannot {action} upload revision {revision_id}: lease expired at "
                f"{state['indexing_lease_until']} (db time {state['db_now']})"
            )
        raise DatabaseError(
            f"Cannot {action} upload revision {revision_id}: unexpected state {dict(state)}"
        )

    def _lock_owned_revision(self, cur, revision_id: int, claim_token: uuid.UUID) -> Dict[str, Any]:
        cur.execute(
            """
            SELECT id, document_id, status, indexing_claim_token, indexing_lease_until,
                   indexing_attempts, clock_timestamp() AS db_now
            FROM document_revisions
            WHERE id = %(rev_id)s
            FOR UPDATE
            """,
            {"rev_id": revision_id},
        )
        state = cur.fetchone()
        if not state:
            raise DatabaseError(f"Upload revision {revision_id} not found")
        if state["indexing_claim_token"] != claim_token:
            raise ClaimTokenMismatchError(f"Upload revision {revision_id} claim token mismatch")
        if state["status"] != "INDEXING":
            raise JobStateError(
                f"Upload revision {revision_id} status is {state['status']}, expected INDEXING"
            )
        if state["indexing_lease_until"] is None or state["indexing_lease_until"] <= state["db_now"]:
            raise LeaseExpiredError(
                f"Upload revision {revision_id} lease expired at {state['indexing_lease_until']}"
            )
        return state

    def claim_uploaded_revision(self) -> Optional[Dict[str, Any]]:
        """Atomically claim one staff-uploaded PDF revision waiting in ``INDEXING``."""
        with self.db.transaction() as conn:
            with conn.cursor() as cur:
                cur.execute(
                    """
                    UPDATE document_revisions
                    SET indexing_claim_token = gen_random_uuid(),
                        indexing_lease_until = clock_timestamp() + %(lease)s::interval,
                        indexing_attempts = indexing_attempts + 1,
                        updated_at = clock_timestamp()
                    WHERE id = (
                        SELECT id
                        FROM document_revisions
                        WHERE status = 'INDEXING'
                          AND crawl_job_id IS NULL
                          AND storage_key IS NOT NULL
                          AND (
                              indexing_lease_until IS NULL
                              OR indexing_lease_until <= clock_timestamp()
                          )
                        ORDER BY updated_at ASC, id ASC
                        LIMIT 1
                        FOR UPDATE SKIP LOCKED
                    )
                    RETURNING id, document_id, storage_key, title, official_url, embedding_model,
                              indexing_claim_token, indexing_lease_until, indexing_attempts
                    """,
                    {"lease": self._lease_interval},
                )
                revision = cur.fetchone()

        if revision:
            logger.info(
                "Claimed uploaded PDF revision %s (doc=%s, attempt=%s/%s, lease until %s)",
                revision["id"],
                revision["document_id"],
                revision["indexing_attempts"],
                self.retry_policy.max_attempts,
                revision["indexing_lease_until"],
            )
        return revision

    def heartbeat(self, revision_id: int, claim_token: uuid.UUID) -> Any:
        """Extend the lease for an owned uploaded PDF revision."""
        with self.db.transaction() as conn:
            with conn.cursor() as cur:
                cur.execute(
                    """
                    UPDATE document_revisions
                    SET indexing_lease_until = clock_timestamp() + %(lease)s::interval,
                        updated_at = clock_timestamp()
                    WHERE id = %(rev_id)s
                      AND indexing_claim_token = %(token)s
                      AND status = 'INDEXING'
                      AND indexing_lease_until > clock_timestamp()
                    RETURNING indexing_lease_until
                    """,
                    {"rev_id": revision_id, "token": claim_token, "lease": self._lease_interval},
                )
                row = cur.fetchone()
                if not row:
                    self._diagnose(cur, revision_id, claim_token, "heartbeat")
        return row["indexing_lease_until"]

    def release_revision(self, revision_id: int, claim_token: uuid.UUID, reason: str = "worker shutdown") -> None:
        """Release an owned upload revision back to the queue without counting the attempt."""
        with self.db.transaction() as conn:
            with conn.cursor() as cur:
                self._lock_owned_revision(cur, revision_id, claim_token)
                cur.execute(
                    """
                    UPDATE document_revisions
                    SET indexing_claim_token = NULL,
                        indexing_lease_until = NULL,
                        indexing_attempts = GREATEST(indexing_attempts - 1, 0),
                        indexing_error = %(msg)s,
                        updated_at = clock_timestamp()
                    WHERE id = %(rev_id)s AND indexing_claim_token = %(token)s
                    """,
                    {
                        "rev_id": revision_id,
                        "token": claim_token,
                        "msg": sanitize_error_message(f"Released: {reason}"),
                    },
                )
        logger.info("Released uploaded PDF revision %s back to queue (%s)", revision_id, reason)

    def fail_revision(
        self,
        revision_id: int,
        claim_token: uuid.UUID,
        error_message: str,
        *,
        retryable: bool,
    ) -> str:
        """Schedule retry (keeping INDEXING with future lease) or mark FAILED permanently."""
        message = sanitize_error_message(error_message)
        with self.db.transaction() as conn:
            with conn.cursor() as cur:
                state = self._lock_owned_revision(cur, revision_id, claim_token)
                attempt_no = state["indexing_attempts"]

                cur.execute(
                    "DELETE FROM document_chunks WHERE revision_id = %(rev_id)s",
                    {"rev_id": revision_id},
                )

                if self.retry_policy.should_retry(attempt_no, retryable):
                    delay = self.retry_policy.delay_seconds(attempt_no)
                    cur.execute(
                        """
                        UPDATE document_revisions
                        SET indexing_claim_token = NULL,
                            indexing_lease_until = clock_timestamp() + make_interval(secs => %(delay)s),
                            indexing_error = %(msg)s,
                            updated_at = clock_timestamp()
                        WHERE id = %(rev_id)s AND indexing_claim_token = %(token)s
                        RETURNING indexing_lease_until
                        """,
                        {"rev_id": revision_id, "token": claim_token, "delay": delay, "msg": message},
                    )
                    row = cur.fetchone()
                    logger.warning(
                        "Upload revision %s failed (attempt %s/%s), retrying after %s: %s",
                        revision_id, attempt_no, self.retry_policy.max_attempts,
                        row["indexing_lease_until"], message,
                    )
                    return "INDEXING"

                cur.execute(
                    """
                    UPDATE document_revisions
                    SET status = 'FAILED',
                        indexing_claim_token = NULL,
                        indexing_lease_until = NULL,
                        indexing_error = %(msg)s,
                        updated_at = clock_timestamp()
                    WHERE id = %(rev_id)s AND indexing_claim_token = %(token)s
                    RETURNING id
                    """,
                    {"rev_id": revision_id, "token": claim_token, "msg": message},
                )
                cur.fetchone()
                logger.error(
                    "Upload revision %s permanently FAILED after %s attempt(s)%s: %s",
                    revision_id, attempt_no, "" if retryable else " (non-retryable)", message,
                )
                return "FAILED"

    def process_revision(
        self,
        revision: Dict[str, Any],
        *,
        job_context: Optional[JobContext] = None,
    ) -> int:
        """Extract, chunk, embed, and persist chunks for a claimed upload revision.

        Returns:
            Number of indexed chunks persisted.
        """
        revision_id = revision["id"]
        claim_token = revision["indexing_claim_token"]
        official_url = revision.get("official_url") or f"upload://{revision_id}"

        if job_context:
            job_context.checkpoint()

        expected_model = revision.get("embedding_model")
        if expected_model and expected_model != self.embedding_model:
            raise ValidationError(
                f"Upload revision {revision_id} requires embedding model {expected_model!r}, "
                f"but worker is configured with {self.embedding_model!r}"
            )

        pdf_path = self._resolve_upload_path(revision["storage_key"])
        if not pdf_path.is_file():
            raise ValidationError(f"Uploaded PDF file not found on disk: {revision['storage_key']}")

        pdf_bytes = pdf_path.read_bytes()
        extracted = self.pdf_extractor.extract(pdf_bytes, url=official_url)
        metadata = extracted.get("metadata") or {}
        if metadata.get("partial_extraction"):
            failed_pages = metadata.get("failed_pages") or []
            raise ParsingError(
                f"Partial PDF extraction rejected for upload revision {revision_id} "
                f"(failed_pages={failed_pages}, truncated={metadata.get('truncated')})"
            )

        extracted_text = (extracted.get("text") or "").strip()
        if not extracted_text:
            raise EmptyContentError(f"Uploaded PDF revision {revision_id} contains no extractable text")

        chunks = self.chunker.chunk_text(extracted_text)
        if not chunks:
            raise EmptyContentError(f"Chunker produced 0 chunks for upload revision {revision_id}")

        if job_context:
            job_context.checkpoint()

        # Generate embeddings OUTSIDE any DB transaction
        chunk_bodies = [c["body"] for c in chunks]
        embeddings = self.embedder.embed_batch(chunk_bodies, job_context=job_context)
        if len(embeddings) != len(chunks):
            raise ChunkCountMismatchError(
                f"Embedder returned {len(embeddings)} vectors for {len(chunks)} chunks"
            )

        if job_context:
            job_context.checkpoint()

        embedded_chunks = [
            {
                "revision_id": revision_id,
                "position": chunk["position"],
                "body": chunk["body"],
                "locator": chunk.get("locator"),
                "embedding": embedding,
            }
            for chunk, embedding in zip(chunks, embeddings)
        ]

        expected_count = len(embedded_chunks)
        with self.db.transaction() as conn:
            with conn.cursor() as cur:
                self._lock_owned_revision(cur, revision_id, claim_token)

                cur.execute(
                    "DELETE FROM document_chunks WHERE revision_id = %(rev_id)s",
                    {"rev_id": revision_id},
                )
                cur.executemany(
                    """
                    INSERT INTO document_chunks (revision_id, position, body, locator, embedding)
                    VALUES (%(revision_id)s, %(position)s, %(body)s, %(locator)s, %(embedding)s)
                    """,
                    embedded_chunks,
                )

                cur.execute(
                    """
                    SELECT
                        COUNT(*) AS total,
                        COUNT(DISTINCT position) AS unique_positions,
                        MIN(position) AS min_pos,
                        MAX(position) AS max_pos,
                        COUNT(*) FILTER (WHERE length(trim(body)) = 0 OR embedding IS NULL) AS invalid_rows
                    FROM document_chunks
                    WHERE revision_id = %(rev_id)s
                    """,
                    {"rev_id": revision_id},
                )
                integrity = cur.fetchone()
                if (
                    integrity["invalid_rows"] > 0
                    or integrity["total"] != expected_count
                    or integrity["unique_positions"] != expected_count
                    or integrity["min_pos"] != 0
                    or integrity["max_pos"] != expected_count - 1
                ):
                    raise ChunkCountMismatchError(
                        f"Upload revision {revision_id} integrity check failed: {dict(integrity)}"
                    )

                cur.execute(
                    """
                    UPDATE document_revisions
                    SET status = 'PENDING',
                        expected_chunk_count = %(expected_count)s,
                        indexing_claim_token = NULL,
                        indexing_lease_until = NULL,
                        indexing_error = NULL,
                        updated_at = clock_timestamp()
                    WHERE id = %(rev_id)s
                      AND indexing_claim_token = %(token)s
                      AND status = 'INDEXING'
                      AND indexing_lease_until > clock_timestamp()
                    RETURNING id
                    """,
                    {
                        "rev_id": revision_id,
                        "token": claim_token,
                        "expected_count": expected_count,
                    },
                )
                if not cur.fetchone():
                    self._diagnose(cur, revision_id, claim_token, "complete")

        logger.info(
            "Indexed uploaded PDF revision %s with %d chunk(s); transitioned INDEXING -> PENDING",
            revision_id,
            expected_count,
        )
        return expected_count


PERMANENT_UPLOAD_ERRORS = (
    ValidationError,
    EmptyContentError,
    ParsingError,
    ContentTooLargeError,
    UnsupportedContentTypeError,
    FileNotFoundError,
)
