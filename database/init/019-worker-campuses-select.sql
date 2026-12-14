-- Migration 019: Grant utc_worker read-only access to campuses reference table
-- Allows CrawlEngine to resolve campus_id dynamically by campus code ('GHA', 'GSA')
-- instead of hardcoding identity values that may differ across databases.
-- Idempotent: safe to run multiple times.

BEGIN;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'utc_worker') THEN
        GRANT SELECT ON campuses TO utc_worker;
        IF NOT has_table_privilege('utc_worker', 'campuses', 'SELECT') THEN
            RAISE EXCEPTION 'Migration 019 verification failed: utc_worker missing SELECT on campuses';
        END IF;
        RAISE NOTICE 'Migration 019 completed: granted SELECT on campuses to utc_worker';
    ELSE
        RAISE NOTICE 'Migration 019 skipped: role utc_worker does not exist';
    END IF;
END $$;

COMMIT;

