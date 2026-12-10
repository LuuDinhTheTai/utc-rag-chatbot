BEGIN;

-- Resolve effective permissions at read time so later grants to a lower role
-- are inherited automatically. role_permissions stores direct grants.
CREATE OR REPLACE VIEW effective_role_permissions AS
WITH RECURSIVE inheritance(role_code, inherited_role_code) AS (
    VALUES ('ADMIN', 'EDITOR'), ('EDITOR', 'LECTURER'), ('LECTURER', 'STUDENT')
), role_closure(role_code, inherited_role_code) AS (
    SELECT code, code FROM roles
    UNION
    SELECT r.role_code, i.inherited_role_code
    FROM role_closure r
    JOIN inheritance i ON i.role_code = r.inherited_role_code
)
SELECT DISTINCT r.role_code, p.permission_code
FROM role_closure r
JOIN role_permissions p ON p.role_code = r.inherited_role_code;

COMMIT;
