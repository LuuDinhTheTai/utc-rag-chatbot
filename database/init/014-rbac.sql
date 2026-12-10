BEGIN;

CREATE TABLE IF NOT EXISTS roles (
    code text PRIMARY KEY,
    allows_campus_scope boolean NOT NULL,
    UNIQUE (code, allows_campus_scope)
);

CREATE TABLE IF NOT EXISTS permissions (
    code text PRIMARY KEY
);

CREATE TABLE IF NOT EXISTS role_permissions (
    role_code text REFERENCES roles(code) ON DELETE CASCADE,
    permission_code text REFERENCES permissions(code) ON DELETE CASCADE,
    PRIMARY KEY (role_code, permission_code)
);

INSERT INTO roles (code, allows_campus_scope) VALUES
    ('STUDENT', false), ('STAFF_EDITOR', true), ('STAFF_REVIEWER', true),
    ('TECH_OPERATOR', false), ('ADMIN', false)
ON CONFLICT (code) DO NOTHING;

INSERT INTO permissions (code) VALUES
    ('EDITORIAL_READ'), ('EDITORIAL_WRITE'), ('EDITORIAL_REVIEW'),
    ('DOCUMENT_READ'), ('DOCUMENT_WRITE'), ('DOCUMENT_REVIEW'),
    ('PROGRAM_READ'), ('PROGRAM_WRITE'), ('INGESTION_OPERATE'),
    ('ACCOUNT_READ'), ('ACCOUNT_MANAGE'), ('ROLE_ASSIGNMENT_MANAGE')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (role_code, permission_code) VALUES
    ('STAFF_EDITOR', 'EDITORIAL_READ'), ('STAFF_EDITOR', 'EDITORIAL_WRITE'),
    ('STAFF_EDITOR', 'DOCUMENT_READ'), ('STAFF_EDITOR', 'DOCUMENT_WRITE'),
    ('STAFF_EDITOR', 'PROGRAM_READ'), ('STAFF_EDITOR', 'PROGRAM_WRITE'),
    ('STAFF_REVIEWER', 'EDITORIAL_READ'), ('STAFF_REVIEWER', 'EDITORIAL_REVIEW'),
    ('STAFF_REVIEWER', 'DOCUMENT_READ'), ('STAFF_REVIEWER', 'DOCUMENT_REVIEW'),
    ('STAFF_REVIEWER', 'PROGRAM_READ'),
    ('TECH_OPERATOR', 'INGESTION_OPERATE'),
    ('ADMIN', 'ACCOUNT_READ'), ('ADMIN', 'ACCOUNT_MANAGE'),
    ('ADMIN', 'ROLE_ASSIGNMENT_MANAGE')
ON CONFLICT DO NOTHING;

-- A scoped assignment must reference a role that supports campus scope.
ALTER TABLE role_assignments
    ADD COLUMN campus_scoped_role text GENERATED ALWAYS AS
        (CASE WHEN campus_id IS NOT NULL THEN role_code END) STORED,
    ADD COLUMN requires_campus_scope boolean GENERATED ALWAYS AS (true) STORED,
    ADD CONSTRAINT role_assignments_role_fkey FOREIGN KEY (role_code) REFERENCES roles(code),
    ADD CONSTRAINT role_assignments_campus_role_fkey
        FOREIGN KEY (campus_scoped_role, requires_campus_scope)
        REFERENCES roles(code, allows_campus_scope);

COMMIT;
