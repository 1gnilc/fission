-- Pending Withdrawal count authorization for Admin Pending Work polling.
-- Baseline: 454dbbe6d2f1fd6c227d8eafb2ab929ad84f93d1.
-- Requires 01_payment_administration.sql in this directory.
-- This changeset is intentionally one-shot and non-idempotent.

SET NAMES utf8mb4;

-- BEGIN PREFLIGHT
CREATE TEMPORARY TABLE pending_work_migration_issue (
    issue_type varchar(64) NOT NULL,
    source_id varchar(191) NOT NULL,
    detail varchar(1000) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO pending_work_migration_issue (
    issue_type, source_id, detail
)
SELECT 'ROLE_NOT_FOUND', required_role.code, 'required role is unavailable'
FROM (
    SELECT 'finance:manager' AS code
    UNION ALL SELECT 'withdrawal:manager'
) required_role
LEFT JOIN az_role role
  ON role.code = required_role.code
 AND role.del = 0
WHERE role.id IS NULL;

INSERT INTO pending_work_migration_issue (
    issue_type, source_id, detail
)
SELECT 'TARGET_ALREADY_EXISTS', permission.code, 'permission'
FROM az_permission permission
WHERE permission.code = 'POST:/withdrawal-admin/pending-count';

SELECT issue_type, source_id, detail
FROM pending_work_migration_issue
ORDER BY issue_type, source_id;

CREATE TEMPORARY TABLE pending_work_migration_gate (
    issue_count bigint NOT NULL,
    CONSTRAINT ck_pending_work_migration_gate
        CHECK (issue_count = 0)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO pending_work_migration_gate (issue_count)
SELECT COUNT(*) FROM pending_work_migration_issue;

DROP TEMPORARY TABLE pending_work_migration_gate;
DROP TEMPORARY TABLE pending_work_migration_issue;
-- END PREFLIGHT

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
)
VALUES (
    0, UTC_TIMESTAMP(6), NULL,
    'POST:/withdrawal-admin/pending-count',
    'POST:/withdrawal-admin/pending-count',
    '/withdrawal-admin/pending-count', 'POST', 0, 1
);

INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
FROM az_role role
JOIN az_permission permission
  ON permission.code = 'POST:/withdrawal-admin/pending-count'
WHERE role.code IN ('finance:manager', 'withdrawal:manager')
  AND role.del = 0;
