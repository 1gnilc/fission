-- Issue #59 additive migration.
-- Requires 00_admin_capability_roles.sql in this directory.
-- This script is idempotent and may be rerun after an interrupted deployment.

SET NAMES utf8mb4;

ALTER TABLE nv_customer
    MODIFY COLUMN ever_deposited tinyint(1) NOT NULL DEFAULT 0
        COMMENT '是否为已充值客户（已应用至少一笔成功 Collection Payment Sub-Transaction）';

UPDATE nv_customer customer
   SET customer.ever_deposited = 1
 WHERE customer.del = 0
   AND customer.ever_deposited = 0
   AND EXISTS (
       SELECT 1
         FROM nv_deposit deposit_record
         JOIN nv_payment_transaction payment_transaction
           ON payment_transaction.type = 'DEPOSIT'
          AND payment_transaction.ref_id = deposit_record.id
          AND payment_transaction.operation = 'COLLECTION'
         JOIN nv_payment_sub_transaction payment_fact
           ON payment_fact.transaction_no = payment_transaction.transaction_no
          AND payment_fact.outcome = 'SUCCEEDED'
          AND payment_fact.payment_type IS NOT NULL
        WHERE deposit_record.customer_id = customer.id
   );

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, remark, public_access, built_in
) VALUES (
    0, UTC_TIMESTAMP(6), NULL,
    'GET:/customer/team-info/{id}',
    'GET:/customer/team-info/{id}',
    '/customer/team-info/{id}',
    'GET', NULL, 0, 1
)
ON DUPLICATE KEY UPDATE
    del = 0,
    update_time = UTC_TIMESTAMP(6),
    name = VALUES(name),
    target_identifier = VALUES(target_identifier),
    target_qualifier = VALUES(target_qualifier),
    public_access = 0,
    built_in = 1;

INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
  FROM az_role role
  JOIN az_permission permission
    ON permission.code = 'GET:/customer/team-info/{id}'
   AND permission.del = 0
 WHERE role.del = 0
   AND role.code IN (
       'customer:account:manage',
       'customer:balance-and-earning:manage',
       'customer:referral:manage',
       'customer:withdrawal-account:manage'
   )
   AND NOT EXISTS (
       SELECT 1
         FROM az_role_permission binding
        WHERE binding.role_id = role.id
          AND binding.permission_id = permission.id
          AND binding.del = 0
   );
