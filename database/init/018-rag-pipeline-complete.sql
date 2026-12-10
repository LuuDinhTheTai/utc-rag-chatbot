-- Migration 018: Complete RAG pipeline schema support, hybrid search indexes,
-- uploaded PDF worker lease fencing, and default operational seeds.
-- Idempotent: safe on fresh databases, existing volumes, and repeated seed runs.
\set ON_ERROR_STOP on
BEGIN;

-- ============================================================================
-- 1. Extensions and Vietnamese accent-folding immutable wrapper
-- ============================================================================
CREATE EXTENSION IF NOT EXISTS unaccent;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE OR REPLACE FUNCTION public.immutable_unaccent(text)
RETURNS text
LANGUAGE sql
IMMUTABLE
PARALLEL SAFE
STRICT
AS $func$
    SELECT public.unaccent('public.unaccent'::regdictionary, $1)
$func$;

-- ============================================================================
-- 2. Hybrid Retrieval Indexes (pgvector HNSW + unaccent Full-Text GIN)
-- ============================================================================
CREATE INDEX IF NOT EXISTS idx_document_chunks_embedding_hnsw
    ON document_chunks
    USING hnsw (embedding vector_cosine_ops);

CREATE INDEX IF NOT EXISTS idx_document_chunks_fts_gin
    ON document_chunks
    USING gin (to_tsvector('simple', public.immutable_unaccent(body)));

CREATE INDEX IF NOT EXISTS idx_document_revisions_title_fts_gin
    ON document_revisions
    USING gin (to_tsvector('simple', public.immutable_unaccent(title)));

-- ============================================================================
-- 3. Uploaded PDF Worker Lease Columns & FAILED Status Support
-- ============================================================================
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'document_revisions'
          AND column_name = 'indexing_lease_until'
    ) THEN
        ALTER TABLE document_revisions ADD COLUMN indexing_lease_until timestamptz;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'document_revisions'
          AND column_name = 'indexing_attempts'
    ) THEN
        ALTER TABLE document_revisions ADD COLUMN indexing_attempts integer NOT NULL DEFAULT 0;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'document_revisions'
          AND column_name = 'indexing_error'
    ) THEN
        ALTER TABLE document_revisions ADD COLUMN indexing_error text;
    END IF;
END $$;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE table_schema = current_schema()
          AND table_name = 'document_revisions'
          AND constraint_name = 'document_revisions_status_check'
    ) THEN
        ALTER TABLE document_revisions DROP CONSTRAINT document_revisions_status_check;
    END IF;

    ALTER TABLE document_revisions
        ADD CONSTRAINT document_revisions_status_check
        CHECK (status IN ('INDEXING', 'PENDING', 'PUBLISHED', 'ARCHIVED', 'REVOKED', 'FAILED'));
END $$;

CREATE INDEX IF NOT EXISTS idx_document_revisions_upload_queue
    ON document_revisions (updated_at, id)
    WHERE status = 'INDEXING' AND crawl_job_id IS NULL AND storage_key IS NOT NULL;

-- ============================================================================
-- 4. Default Official Crawl Sources (Live Crawler)
-- ============================================================================
INSERT INTO crawl_sources (
    base_url,
    enabled,
    sitemap_url,
    rate_limit_seconds,
    allowed_path_patterns,
    excluded_path_patterns,
    crawl_interval_hours
)
VALUES
    (
        'https://tuyensinh.utc.edu.vn',
        true,
        'https://tuyensinh.utc.edu.vn/sitemap.xml',
        2.0,
        '{}',
        ARRAY['/user/', '/admin/', '/search', '\.(jpg|jpeg|png|gif|webp|svg|ico|css|js|zip|rar)$'],
        6
    ),
    (
        'https://tuyensinh.utc2.edu.vn',
        true,
        'https://tuyensinh.utc2.edu.vn/sitemap.xml',
        2.0,
        '{}',
        ARRAY['/user/', '/admin/', '/search', '\.(jpg|jpeg|png|gif|webp|svg|ico|css|js|zip|rar)$'],
        12
    )
ON CONFLICT (base_url) DO NOTHING;

-- ============================================================================
-- 5. Default Chat Suggestions (Welcome Prompts)
-- ============================================================================
INSERT INTO chat_suggestions (topic_code, question_text, display_order, enabled)
SELECT v.topic_code, v.question_text, v.display_order, true
FROM (
    VALUES
        ('METHODS',          'Trường Đại học Giao thông vận tải (UTC) áp dụng những phương thức xét tuyển nào?', 1),
        ('QUOTA',            'Chỉ tiêu tuyển sinh và tổ hợp môn xét tuyển ngành Công nghệ thông tin (7480201) là gì?', 2),
        ('PROGRAMS',         'UTC có những chương trình đào tạo chất lượng cao hoặc tiên tiến nào tại cơ sở Hà Nội (GHA)?', 3),
        ('SCORE_CONVERSION', 'Cách tính điểm xét tuyển và quy đổi điểm học bạ, HSA, TSA sang thang 30 như thế nào?', 4),
        ('TUITION',          'Học phí dự kiến các chương trình đào tạo của UTC là bao nhiêu?', 5),
        ('SCHOLARSHIP',      'Nhà trường có chính sách học bổng nào dành cho tân sinh viên và các ngành kỹ thuật?', 6),
        ('ENROLLMENT',       'Các mốc thời gian đăng ký xét tuyển và hồ sơ nhập học cần chuẩn bị gồm những gì?', 7),
        ('CAMPUS',           'Đăng ký xét tuyển tại cơ sở Hà Nội (GHA) và Phân hiệu TP.HCM (GSA) có điểm gì cần lưu ý?', 8)
) AS v(topic_code, question_text, display_order)
WHERE NOT EXISTS (
    SELECT 1 FROM chat_suggestions s
    WHERE s.topic_code = v.topic_code AND s.question_text = v.question_text
);

COMMIT;
