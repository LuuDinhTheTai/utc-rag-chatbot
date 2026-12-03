-- Run against a disposable initialized database and verify repeated seed stability.
\set ON_ERROR_STOP on
CREATE TEMP TABLE offerings_before AS
SELECT p.code, p.id AS parent_program_key, po.*
FROM program_offerings po
JOIN programs p ON p.id=po.program_id
JOIN campuses c ON c.id=po.campus_id
WHERE c.code='GHA' AND po.entry_year=2026 AND po.listed;
\ir ../init/012-seed-unipath-gha.sql
\ir ../init/012-seed-unipath-gha.sql
\ir ../init/013-seed-utc-modules.sql
\ir ../init/013-seed-utc-modules.sql
DO $$ BEGIN
    IF (SELECT count(*) FROM offerings_before)<>54 THEN
        RAISE EXCEPTION 'Expected 54 initialized offerings';
    END IF;
    IF (SELECT count(*) FROM program_offerings po JOIN campuses c ON c.id=po.campus_id
        WHERE c.code='GHA' AND po.entry_year=2026 AND po.listed)<>54 THEN
        RAISE EXCEPTION 'Repeated seed changed the offering count';
    END IF;
    IF EXISTS (
        SELECT 1 FROM offerings_before b
        LEFT JOIN programs p ON p.id=b.parent_program_key AND p.code=b.code
        LEFT JOIN program_offerings po ON po.id=b.id AND po.program_id=p.id
        WHERE po.id IS NULL OR po.quota IS DISTINCT FROM b.quota
           OR po.tuition_min_vnd IS DISTINCT FROM b.tuition_min_vnd
           OR po.tuition_max_vnd IS DISTINCT FROM b.tuition_max_vnd
           OR po.admission_methods IS DISTINCT FROM b.admission_methods
           OR po.combination_codes IS DISTINCT FROM b.combination_codes
           OR po.program_tags IS DISTINCT FROM b.program_tags
           OR po.displayed_cutoff IS DISTINCT FROM b.displayed_cutoff
    ) THEN
        RAISE EXCEPTION 'Repeated seed changed IDs or offering data';
    END IF;
    IF to_regclass('public.program_catalog_entries') IS NOT NULL
       OR to_regclass('public.api_program_catalog') IS NOT NULL THEN
        RAISE EXCEPTION 'The removed catalog table/view still exists';
    END IF;
END $$;
SELECT 'Seed checks passed: 54 stable offerings, no separate source table.' AS result;
