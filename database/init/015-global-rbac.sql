BEGIN;

LOCK TABLE users, roles, role_assignments, role_permissions IN SHARE ROW EXCLUSIVE MODE;

ALTER TABLE role_assignments
    DROP CONSTRAINT role_assignments_campus_role_fkey,
    DROP COLUMN campus_scoped_role,
    DROP COLUMN requires_campus_scope;

ALTER TABLE roles DROP COLUMN allows_campus_scope;
INSERT INTO roles(code) VALUES ('GUEST'), ('LECTURER'), ('EDITOR');

INSERT INTO role_permissions(role_code, permission_code)
SELECT CASE role_code
           WHEN 'STAFF_EDITOR' THEN 'EDITOR'
           WHEN 'STAFF_REVIEWER' THEN 'LECTURER'
           WHEN 'TECH_OPERATOR' THEN 'ADMIN'
       END,
       permission_code
FROM role_permissions
WHERE role_code IN ('STAFF_EDITOR', 'STAFF_REVIEWER', 'TECH_OPERATOR')
ON CONFLICT DO NOTHING;

-- Invalidate affected sessions, including administrators gaining ingestion rights.
UPDATE users
SET auth_epoch = auth_epoch + 1
WHERE id IN (
    SELECT user_id FROM role_assignments
    WHERE role_code IN ('STAFF_EDITOR', 'STAFF_REVIEWER', 'TECH_OPERATOR', 'ADMIN')
);

-- A scoped grant cannot be promoted to a global grant automatically.
-- An operator grant cannot be promoted to account administration either.
DELETE FROM role_assignments
WHERE campus_id IS NOT NULL OR role_code = 'TECH_OPERATOR';

UPDATE role_assignments
SET role_code = CASE role_code WHEN 'STAFF_EDITOR' THEN 'EDITOR' ELSE 'LECTURER' END
WHERE role_code IN ('STAFF_EDITOR', 'STAFF_REVIEWER');

ALTER TABLE role_assignments
    DROP COLUMN campus_id,
    ADD CONSTRAINT role_assignments_user_role_key UNIQUE (user_id, role_code);

DELETE FROM roles WHERE code IN ('STAFF_EDITOR', 'STAFF_REVIEWER', 'TECH_OPERATOR');

COMMIT;
