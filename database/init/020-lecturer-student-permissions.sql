BEGIN;

-- Keep LECTURER as an assignable role, with its permissions inherited from STUDENT.
-- Move existing direct grants to EDITOR so editorial workflows keep their reviewers.
LOCK TABLE role_permissions IN ACCESS EXCLUSIVE MODE;

WITH lecturer_grants AS (
    DELETE FROM role_permissions
    WHERE role_code = 'LECTURER'
    RETURNING permission_code
)
INSERT INTO role_permissions (role_code, permission_code)
SELECT 'EDITOR', permission_code FROM lecturer_grants
ON CONFLICT (role_code, permission_code) DO NOTHING;

ALTER TABLE role_permissions
    DROP CONSTRAINT IF EXISTS role_permissions_lecturer_inherits_student,
    ADD CONSTRAINT role_permissions_lecturer_inherits_student CHECK (role_code <> 'LECTURER');

COMMIT;
