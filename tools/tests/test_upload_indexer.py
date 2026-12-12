"""Tests for UploadRevisionIndexer: claim, safe file resolution, chunk+locator persistence, and failure transitions."""

import uuid
from datetime import datetime, timedelta, timezone
from pathlib import Path
from unittest.mock import MagicMock, Mock

import pytest

from src.chunker import Chunker
from src.database import Database
from src.embedder import OllamaEmbedder
from src.exceptions import EmptyContentError, ValidationError
from src.extractors.pdf import PDFExtractor
from src.job_manager import RetryPolicy
from src.upload_indexer import UploadRevisionIndexer


def _setup_tx(mock_db, mock_cursor):
    mock_conn = MagicMock()
    mock_conn.cursor.return_value.__enter__.return_value = mock_cursor
    mock_conn.cursor.return_value.__exit__.return_value = False
    mock_db.transaction = MagicMock()
    mock_db.transaction.return_value.__enter__.return_value = mock_conn
    mock_db.transaction.return_value.__exit__.return_value = False
    return mock_conn


@pytest.fixture
def mock_db():
    return Mock(spec=Database)


@pytest.fixture
def mock_embedder():
    emb = Mock(spec=OllamaEmbedder)
    emb.embed_batch.side_effect = lambda texts, job_context=None: [[0.2] * 768 for _ in texts]
    return emb


def test_rejects_path_traversal_storage_key(tmp_path: Path, mock_db, mock_embedder):
    indexer = UploadRevisionIndexer(
        database=mock_db,
        embedder=mock_embedder,
        embedding_model="embeddinggemma:300m-qat-q4_0",
        upload_directory=str(tmp_path),
    )
    for bad in ("../secret.pdf", "/etc/passwd", "sub/dir.pdf", "a\\b.pdf", ""):
        with pytest.raises(ValidationError):
            indexer._resolve_upload_path(bad)


def test_process_uploaded_pdf_persists_chunks_with_locator_and_marks_pending(
    tmp_path: Path, mock_db, mock_embedder
):
    pdf_file = tmp_path / "sample.pdf"
    pdf_file.write_bytes(b"%PDF-1.4 dummy bytes")

    pdf_extractor = Mock(spec=PDFExtractor)
    pdf_extractor.extract.return_value = {
        "text": "[Page 1]\n\n# Thông báo tuyển sinh\n\nChỉ tiêu ngành 7480201 là 180 sinh viên.",
        "title": "Thông báo tuyển sinh",
        "metadata": {"num_pages": 1, "partial_extraction": False},
    }

    mock_cursor = MagicMock()
    _setup_tx(mock_db, mock_cursor)
    token = uuid.uuid4()
    now = datetime.now(timezone.utc)
    future = now + timedelta(minutes=10)

    fetchone_results = iter(
        [
            {
                "id": 42,
                "document_id": 7,
                "status": "INDEXING",
                "indexing_claim_token": token,
                "indexing_lease_until": future,
                "indexing_attempts": 1,
                "db_now": now,
            },
            {"total": 1, "unique_positions": 1, "min_pos": 0, "max_pos": 0, "invalid_rows": 0},
            {"id": 42},
        ]
    )
    mock_cursor.fetchone.side_effect = lambda: next(fetchone_results)

    indexer = UploadRevisionIndexer(
        database=mock_db,
        embedder=mock_embedder,
        embedding_model="embeddinggemma:300m-qat-q4_0",
        upload_directory=str(tmp_path),
        pdf_extractor=pdf_extractor,
        chunker=Chunker(min_chunk_size=10, target_chunk_size=200, max_chunk_size=400, overlap_size=0),
    )

    count = indexer.process_revision(
        {
            "id": 42,
            "document_id": 7,
            "storage_key": "sample.pdf",
            "title": "Thông báo tuyển sinh",
            "official_url": "https://tuyensinh.utc.edu.vn/tb-2026.pdf",
            "embedding_model": "embeddinggemma:300m-qat-q4_0",
            "indexing_claim_token": token,
            "indexing_attempts": 1,
        }
    )

    assert count == 1
    mock_embedder.embed_batch.assert_called_once()
    # Verify executemany inserted locator into document_chunks
    sql_inserted, rows_inserted = mock_cursor.executemany.call_args.args
    assert "locator" in sql_inserted
    assert rows_inserted[0]["locator"] == "Trang 1 · Thông báo tuyển sinh"


def test_fail_revision_retries_transient_then_marks_failed(tmp_path: Path, mock_db, mock_embedder):
    mock_cursor = MagicMock()
    _setup_tx(mock_db, mock_cursor)
    token = uuid.uuid4()
    now = datetime.now(timezone.utc)
    future = now + timedelta(minutes=10)

    indexer = UploadRevisionIndexer(
        database=mock_db,
        embedder=mock_embedder,
        embedding_model="embeddinggemma:300m-qat-q4_0",
        upload_directory=str(tmp_path),
        retry_policy=RetryPolicy(max_attempts=3, base_delay_seconds=10, max_delay_seconds=60, jitter_ratio=0.0),
    )

    # Attempt 1 retryable -> stays INDEXING with retry delay
    seq1 = iter(
        [
            {
                "id": 9,
                "document_id": 1,
                "status": "INDEXING",
                "indexing_claim_token": token,
                "indexing_lease_until": future,
                "indexing_attempts": 1,
                "db_now": now,
            },
            {"indexing_lease_until": future},
        ]
    )
    mock_cursor.fetchone.side_effect = lambda: next(seq1)
    assert indexer.fail_revision(9, token, "Ollama timeout", retryable=True) == "INDEXING"

    # Permanent error -> immediately FAILED
    seq2 = iter(
        [
            {
                "id": 9,
                "document_id": 1,
                "status": "INDEXING",
                "indexing_claim_token": token,
                "indexing_lease_until": future,
                "indexing_attempts": 1,
                "db_now": now,
            },
            {"id": 9},
        ]
    )
    mock_cursor.fetchone.side_effect = lambda: next(seq2)
    assert indexer.fail_revision(9, token, "Scanned PDF without text", retryable=False) == "FAILED"


def test_process_revision_raises_validation_error_when_model_mismatches(tmp_path: Path, mock_db, mock_embedder):
    pdf_file = tmp_path / "sample.pdf"
    pdf_file.write_bytes(b"%PDF-1.4")
    indexer = UploadRevisionIndexer(
        database=mock_db,
        embedder=mock_embedder,
        embedding_model="embeddinggemma:300m-qat-q4_0",
        upload_directory=str(tmp_path),
    )
    with pytest.raises(ValidationError, match="embedding model"):
        indexer.process_revision(
            {
                "id": 11,
                "document_id": 1,
                "storage_key": "sample.pdf",
                "official_url": "https://tuyensinh.utc.edu.vn/x.pdf",
                "embedding_model": "other-model",
                "indexing_claim_token": uuid.uuid4(),
                "indexing_attempts": 1,
            }
        )


def test_process_revision_raises_empty_content_for_blank_pdf(tmp_path: Path, mock_db, mock_embedder):
    pdf_file = tmp_path / "blank.pdf"
    pdf_file.write_bytes(b"%PDF-1.4")
    pdf_extractor = Mock(spec=PDFExtractor)
    pdf_extractor.extract.side_effect = EmptyContentError("No extractable text")
    indexer = UploadRevisionIndexer(
        database=mock_db,
        embedder=mock_embedder,
        embedding_model="embeddinggemma:300m-qat-q4_0",
        upload_directory=str(tmp_path),
        pdf_extractor=pdf_extractor,
    )
    with pytest.raises(EmptyContentError):
        indexer.process_revision(
            {
                "id": 12,
                "document_id": 1,
                "storage_key": "blank.pdf",
                "official_url": "https://tuyensinh.utc.edu.vn/blank.pdf",
                "embedding_model": "embeddinggemma:300m-qat-q4_0",
                "indexing_claim_token": uuid.uuid4(),
                "indexing_attempts": 1,
            }
        )
