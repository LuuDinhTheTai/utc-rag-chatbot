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
SQL

psql -X -v ON_ERROR_STOP=1 \
  -f /seed/init/011-program-offering-details.sql \
  -f /seed/init/012-seed-unipath-gha.sql \
  -f /seed/init/013-seed-utc-modules.sql \
  -f /seed/init/016-score-conversion-2026.sql \
  -f /seed/init/017-role-permission-inheritance.sql

if [ "${SEED_DEMO_ACCOUNTS:-false}" = true ]; then
  psql -X -v ON_ERROR_STOP=1 -f /seed/scripts/enable-demo-accounts.sql
fi
