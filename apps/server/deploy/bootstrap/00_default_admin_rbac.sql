-- One-time authorization bootstrap for a newly initialized database.
-- Run only after deploy/sql/21_admin_capability_roles.sql.
-- This script is not part of repeatable current-schema initialization.

SET NAMES utf8mb4;

DROP TEMPORARY TABLE IF EXISTS default_admin_rbac_bootstrap_gate;
CREATE TEMPORARY TABLE default_admin_rbac_bootstrap_gate (
    check_value tinyint NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO default_admin_rbac_bootstrap_gate (check_value)
SELECT CASE
           WHEN EXISTS (
                SELECT 1
                  FROM sys_admin admin
                  JOIN az_user rbac_user
                    ON rbac_user.id = admin.user_id
                   AND rbac_user.del = 0
                 WHERE admin.username = 'admin'
                   AND admin.del = 0
           )
            AND EXISTS (
                SELECT 1
                  FROM az_role role
                 WHERE role.code = 'rbac:manager'
                   AND role.del = 0
                   AND role.built_in = 1
           )
            AND NOT EXISTS (
                SELECT 1
                  FROM sys_admin admin
                  JOIN az_user_role binding
                    ON binding.user_id = admin.user_id
                   AND binding.del = 0
                  JOIN az_role role
                    ON role.id = binding.role_id
                   AND role.del = 0
                 WHERE admin.del = 0
                   AND role.code <> 'admin'
           )
            AND NOT EXISTS (
                SELECT 1
                  FROM sys_admin admin
                  JOIN az_user_role binding
                    ON binding.user_id = admin.user_id
                  JOIN az_role role
                    ON role.id = binding.role_id
                 WHERE admin.username = 'admin'
                   AND role.code = 'rbac:manager'
           )
           THEN 1
           ELSE NULL
       END;

SELECT 'BOOTSTRAP_TARGET' AS report_type,
       admin.user_id AS rbac_subject_id,
       role.code AS role_code
  FROM sys_admin admin
  JOIN az_role role
    ON role.code = 'rbac:manager'
   AND role.built_in = 1
   AND role.del = 0
 WHERE admin.username = 'admin'
   AND admin.del = 0;

START TRANSACTION;

INSERT INTO az_user_role (
    del, create_time, update_time, user_id, role_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, admin.user_id, role.id
  FROM sys_admin admin
  JOIN az_role role
    ON role.code = 'rbac:manager'
   AND role.del = 0
 WHERE admin.username = 'admin'
   AND admin.del = 0;

COMMIT;

SELECT 'BOOTSTRAP_COMPLETE' AS report_type,
       binding.user_id AS rbac_subject_id,
       role.code AS role_code
  FROM az_user_role binding
  JOIN sys_admin admin
    ON admin.user_id = binding.user_id
   AND admin.username = 'admin'
   AND admin.del = 0
  JOIN az_role role
    ON role.id = binding.role_id
   AND role.code = 'rbac:manager'
   AND role.del = 0
 WHERE binding.del = 0;

DROP TEMPORARY TABLE default_admin_rbac_bootstrap_gate;
