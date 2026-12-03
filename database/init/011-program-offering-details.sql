-- Program information belongs to the offering, not a separate source table.
BEGIN;
ALTER TABLE program_offerings
    ADD COLUMN IF NOT EXISTS listed boolean NOT NULL DEFAULT false,
    ADD COLUMN IF NOT EXISTS quota integer CHECK (quota >= 0),
    ADD COLUMN IF NOT EXISTS tuition_min_vnd bigint CHECK (tuition_min_vnd >= 0),
    ADD COLUMN IF NOT EXISTS tuition_max_vnd bigint CHECK (tuition_max_vnd >= tuition_min_vnd),
    ADD COLUMN IF NOT EXISTS admission_methods jsonb NOT NULL DEFAULT '[]'::jsonb
        CHECK (jsonb_typeof(admission_methods)='array'),
    ADD COLUMN IF NOT EXISTS combination_codes jsonb NOT NULL DEFAULT '[]'::jsonb
        CHECK (jsonb_typeof(combination_codes)='array'),
    ADD COLUMN IF NOT EXISTS program_tags jsonb NOT NULL DEFAULT '[]'::jsonb
        CHECK (jsonb_typeof(program_tags)='array'),
    ADD COLUMN IF NOT EXISTS displayed_cutoff jsonb
        CHECK (jsonb_typeof(displayed_cutoff)='object');

-- Upgrade an existing volume before removing the previous table.
DO $$ BEGIN
    IF to_regclass('public.program_catalog_entries') IS NOT NULL THEN
        UPDATE program_offerings po SET
            listed=true, quota=e.quota,
            tuition_min_vnd=e.tuition_min_vnd, tuition_max_vnd=e.tuition_max_vnd,
            admission_methods=e.admission_methods, combination_codes=e.combination_codes,
            program_tags=coalesce(e.metadata->'program_tags', '[]'::jsonb),
            displayed_cutoff=e.metadata->'displayed_cutoff'
        FROM program_catalog_entries e WHERE e.program_offering_id=po.id;
    END IF;
END $$;
DROP VIEW IF EXISTS api_program_catalog;
DROP TABLE IF EXISTS program_catalog_entries;
COMMIT;
