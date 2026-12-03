-- Activate only fixtures created by the standard seed. Preserve changes made afterwards.
BEGIN;
UPDATE users AS u
SET status = 'ACTIVE',
    password_hash = '$2a$12$KVAdYjHFMIW2HWlpdBLXwuDBWsyEN0oRZwRJZzda1Wiy1tpPA7xmm',
    auth_epoch = u.auth_epoch + 1
FROM (VALUES
    ('STUDENT'),
    ('STAFF_EDITOR'),
    ('STAFF_REVIEWER'),
    ('TECH_OPERATOR'),
    ('ADMIN')
) AS demo(role_code)
WHERE u.email = 'seed-' || lower(demo.role_code) || '@example.invalid'
  AND u.status = 'LOCKED'
  AND u.password_hash = '!disabled-seed-account'
  AND EXISTS (
      SELECT 1 FROM role_assignments r WHERE r.user_id = u.id AND r.role_code = demo.role_code
  );
COMMIT;
