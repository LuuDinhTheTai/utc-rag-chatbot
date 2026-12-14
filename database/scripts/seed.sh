#!/bin/sh
set -eu
psql -X -v ON_ERROR_STOP=1 <<'SQL'
SELECT to_regclass('roles') IS NULL AS needs_role_catalog \gset
\if :needs_role_catalog
    \i /seed/init/014-rbac.sql
\endif
SELECT EXISTS (
    SELECT 1 FROM pg_attribute
    WHERE attrelid = 'role_assignments'::regclass
      AND attname = 'campus_id' AND NOT attisdropped
) AS needs_global_roles \gset
\if :needs_global_roles
    \i /seed/init/015-global-rbac.sql
\endif
SELECT NOT EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = current_schema()
      AND table_name = 'crawl_sources' AND column_name = 'crawl_interval_hours'
) AS needs_crawler_schema \gset
\if :needs_crawler_schema
    \i /seed/init/005-crawler-complete.sql
    \i /seed/init/007-scheduler-support.sql
    \i /seed/init/009-scheduler-indexes.sql
\endif
SQL

psql -X -v ON_ERROR_STOP=1 \
  -f /seed/init/011-program-offering-details.sql \
  -f /seed/init/012-seed-unipath-gha.sql \
  -f /seed/init/013-seed-utc-modules.sql \
  -f /seed/init/016-score-conversion-2026.sql \
  -f /seed/init/017-role-permission-inheritance.sql \
  -f /seed/init/018-rag-pipeline-complete.sql \
  -f /seed/init/019-worker-campuses-select.sql \
  -f /seed/init/020-lecturer-student-permissions.sql

if [ "${SEED_DEMO_ACCOUNTS:-false}" = true ]; then
  psql -X -v ON_ERROR_STOP=1 -f /seed/scripts/enable-demo-accounts.sql
fi
