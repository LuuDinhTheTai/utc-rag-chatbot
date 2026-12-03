#!/bin/sh
set -eu
psql -X -v ON_ERROR_STOP=1 \
  -f /seed/init/011-program-offering-details.sql \
  -f /seed/init/012-seed-unipath-gha.sql \
  -f /seed/init/013-seed-utc-modules.sql

if [ "${SEED_DEMO_ACCOUNTS:-false}" = true ]; then
  psql -X -v ON_ERROR_STOP=1 -f /seed/scripts/enable-demo-accounts.sql
fi
