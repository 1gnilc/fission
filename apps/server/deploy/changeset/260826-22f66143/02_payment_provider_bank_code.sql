-- BEGIN PAYMENT BANK MIGRATION PREFLIGHT
SET @payment_bank_symbol_overrides = COALESCE(
    @payment_bank_symbol_overrides, JSON_OBJECT());

-- Validate every Payment Bank migration dependency before the first persistent
-- DDL/DML statement. The complete issue list is emitted before an explicit stop.
CREATE TEMPORARY TABLE payment_bank_migration_issue (
    issue_type varchar(64) NOT NULL,
    source_id varchar(191) NOT NULL,
    detail varchar(1000) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Runtime Symbol uses Java Locale.ROOT. SQL UPPER handles ASCII names, where
-- both algorithms are identical; non-ASCII names require an exact override.
INSERT INTO payment_bank_migration_issue (issue_type, source_id, detail)
SELECT 'BANK_SYMBOL_OVERRIDE_REQUIRED', CAST(id AS char), name
FROM nv_payment_bank
WHERE CHAR_LENGTH(name) <> LENGTH(name)
  AND JSON_EXTRACT(
      @payment_bank_symbol_overrides, CONCAT('$."', id, '"')) IS NULL;

INSERT INTO payment_bank_migration_issue (issue_type, source_id, detail)
SELECT 'DUPLICATE_SYMBOL', symbol, GROUP_CONCAT(id ORDER BY id)
FROM (
    SELECT id, COALESCE(
        JSON_UNQUOTE(JSON_EXTRACT(
            @payment_bank_symbol_overrides, CONCAT('$."', id, '"'))),
        UPPER(REPLACE(name, ' ', ''))
    ) AS symbol
    FROM nv_payment_bank
) derived
GROUP BY symbol
HAVING COUNT(*) > 1;

INSERT INTO payment_bank_migration_issue (issue_type, source_id, detail)
SELECT 'WITHDRAWAL_BANK_NOT_FOUND', CAST(withdrawal_record.id AS char),
       withdrawal_record.bank_code
FROM nv_withdrawal withdrawal_record
LEFT JOIN nv_payment_bank bank
  ON bank.bank_code = withdrawal_record.bank_code
WHERE bank.id IS NULL;

INSERT INTO payment_bank_migration_issue (issue_type, source_id, detail)
SELECT 'RECIPIENT_BEFORE_BANK_NOT_FOUND', CAST(change_log.id AS char),
       change_log.before_bank_code
FROM nv_withdrawal_recipient_change_log change_log
LEFT JOIN nv_payment_bank bank
  ON bank.bank_code = change_log.before_bank_code
WHERE bank.id IS NULL;

INSERT INTO payment_bank_migration_issue (issue_type, source_id, detail)
SELECT 'RECIPIENT_AFTER_BANK_NOT_FOUND', CAST(change_log.id AS char),
       change_log.after_bank_code
FROM nv_withdrawal_recipient_change_log change_log
LEFT JOIN nv_payment_bank bank
  ON bank.bank_code = change_log.after_bank_code
WHERE bank.id IS NULL;

INSERT INTO payment_bank_migration_issue (issue_type, source_id, detail)
SELECT 'TRANSFER_WITHDRAWAL_NOT_FOUND', transaction_record.transaction_no,
       CONCAT('withdrawal_id=', transaction_record.ref_id)
FROM nv_payment_transaction transaction_record
LEFT JOIN nv_withdrawal withdrawal_record
  ON transaction_record.type = 'WITHDRAWAL'
 AND transaction_record.ref_id = withdrawal_record.id
WHERE transaction_record.operation = 'TRANSFER'
  AND withdrawal_record.id IS NULL;

-- Equal microsecond timestamps cannot prove whether the Attempt preceded the
-- Recipient change, so refuse to invent a historical routing snapshot.
INSERT INTO payment_bank_migration_issue (issue_type, source_id, detail)
SELECT 'AMBIGUOUS_TRANSFER_RECIPIENT_CHANGE_TIME',
       transaction_record.transaction_no,
       CONCAT('change_log_id=', change_log.id)
FROM nv_payment_transaction transaction_record
JOIN nv_withdrawal_recipient_change_log change_log
  ON transaction_record.type = 'WITHDRAWAL'
 AND transaction_record.ref_id = change_log.withdrawal_id
 AND transaction_record.create_time = change_log.create_time
WHERE transaction_record.operation = 'TRANSFER';

INSERT INTO payment_bank_migration_issue (issue_type, source_id, detail)
SELECT 'UNSUPPORTED_PAYMENT_CHANNEL_PROVIDER', CAST(id AS char), provider
FROM nv_payment_channel
WHERE provider NOT IN ('nekpay', 'watchpay', 'suppay');

INSERT INTO payment_bank_migration_issue (issue_type, source_id, detail)
SELECT 'UNSUPPORTED_TRANSACTION_PROVIDER', transaction_no, provider
FROM nv_payment_transaction
WHERE provider IS NOT NULL
  AND provider NOT IN ('nekpay', 'watchpay', 'suppay');

SELECT issue_type, source_id, detail
FROM payment_bank_migration_issue
ORDER BY issue_type, source_id;

CREATE TEMPORARY TABLE payment_bank_migration_gate (
    issue_count bigint NOT NULL,
    CONSTRAINT ck_payment_bank_migration_gate CHECK (issue_count = 0)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO payment_bank_migration_gate (issue_count)
SELECT COUNT(*) FROM payment_bank_migration_issue;

DROP TEMPORARY TABLE payment_bank_migration_gate;
DROP TEMPORARY TABLE payment_bank_migration_issue;
-- END PAYMENT BANK MIGRATION PREFLIGHT
-- BEGIN PAYMENT BANK MIGRATION
ALTER TABLE nv_payment_bank
    ADD COLUMN symbol varchar(400) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL
        COMMENT 'Bank Name 删除 ASCII 空格并按 Locale.ROOT 大写后的唯一标识'
        AFTER name;

UPDATE nv_payment_bank
SET symbol = COALESCE(
    JSON_UNQUOTE(JSON_EXTRACT(
        @payment_bank_symbol_overrides, CONCAT('$."', id, '"'))),
    UPPER(REPLACE(name, ' ', ''))
);

ALTER TABLE nv_payment_bank
    MODIFY COLUMN symbol varchar(400) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin NOT NULL
        COMMENT 'Bank Name 删除 ASCII 空格并按 Locale.ROOT 大写后的唯一标识',
    ADD UNIQUE KEY uk_payment_bank_symbol (symbol);

CREATE TABLE nv_payment_provider_bank_code (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Payment Provider Bank Code ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    payment_bank_id bigint NOT NULL COMMENT 'Payment Bank ID',
    provider varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT 'Payment Provider',
    bank_code varchar(191) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin NOT NULL COMMENT 'Provider-specific Bank Code',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_provider_bank (payment_bank_id, provider),
    UNIQUE KEY uk_payment_provider_bank_code (provider, bank_code),
    CONSTRAINT ck_payment_provider_bank_code_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Payment Provider Bank Code';

INSERT INTO nv_payment_provider_bank_code (
    create_time, update_time, payment_bank_id, provider, bank_code
)
SELECT UTC_TIMESTAMP(6), NULL, id, 'nekpay', bank_code
FROM nv_payment_bank
UNION ALL
SELECT UTC_TIMESTAMP(6), NULL, id, 'watchpay', bank_code
FROM nv_payment_bank;

ALTER TABLE nv_withdrawal
    ADD COLUMN payment_bank_id bigint DEFAULT NULL
        COMMENT 'Payment Bank ID snapshot' AFTER customer_id,
    ADD KEY idx_withdrawal_payment_bank (payment_bank_id);

UPDATE nv_withdrawal withdrawal_record
JOIN nv_payment_bank bank
  ON bank.bank_code = withdrawal_record.bank_code
SET withdrawal_record.payment_bank_id = bank.id;

ALTER TABLE nv_withdrawal
    MODIFY COLUMN payment_bank_id bigint NOT NULL
        COMMENT 'Payment Bank ID snapshot';

ALTER TABLE nv_withdrawal_recipient_change_log
    ADD COLUMN before_payment_bank_id bigint DEFAULT NULL
        AFTER reason,
    ADD COLUMN after_payment_bank_id bigint DEFAULT NULL
        AFTER before_account_number;

UPDATE nv_withdrawal_recipient_change_log change_log
JOIN nv_payment_bank before_bank
  ON before_bank.bank_code = change_log.before_bank_code
JOIN nv_payment_bank after_bank
  ON after_bank.bank_code = change_log.after_bank_code
SET change_log.before_payment_bank_id = before_bank.id,
    change_log.after_payment_bank_id = after_bank.id;

ALTER TABLE nv_withdrawal_recipient_change_log
    MODIFY COLUMN before_payment_bank_id bigint NOT NULL,
    MODIFY COLUMN after_payment_bank_id bigint NOT NULL;

ALTER TABLE nv_payment_transaction
    ADD COLUMN provider_bank_code varchar(191) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL
        COMMENT 'Provider Bank Code snapshot for Transfer'
        AFTER provider_channel_code;

-- A later Recipient change means an earlier Transfer Attempt used the
-- change log's before code rather than the Withdrawal's current code. The
-- first change after the Attempt reconstructs the routing fact at that time.
UPDATE nv_payment_transaction transaction_record
JOIN nv_withdrawal withdrawal_record
  ON transaction_record.type = 'WITHDRAWAL'
 AND transaction_record.ref_id = withdrawal_record.id
LEFT JOIN nv_withdrawal_recipient_change_log next_change
  ON next_change.id = (
      SELECT change_log.id
      FROM nv_withdrawal_recipient_change_log change_log
      WHERE change_log.withdrawal_id = transaction_record.ref_id
        AND change_log.create_time > transaction_record.create_time
      ORDER BY change_log.create_time, change_log.id
      LIMIT 1
  )
SET transaction_record.provider_bank_code = COALESCE(
        next_change.before_bank_code,
        withdrawal_record.bank_code)
WHERE transaction_record.operation = 'TRANSFER';

ALTER TABLE nv_payment_transaction
    ADD CONSTRAINT ck_payment_provider_bank_code CHECK (
        (operation = 'COLLECTION' AND provider_bank_code IS NULL)
        OR (operation = 'TRANSFER' AND provider_bank_code IS NOT NULL)
    );

ALTER TABLE nv_payment_channel
    DROP CHECK ck_payment_channel_provider,
    ADD CONSTRAINT ck_payment_channel_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay')
    );

ALTER TABLE nv_payment_transaction
    ADD CONSTRAINT ck_payment_transaction_provider CHECK (
        provider IS NULL OR provider IN ('nekpay', 'watchpay', 'suppay')
    );

ALTER TABLE nv_withdrawal_recipient_change_log
    DROP COLUMN before_bank_code,
    DROP COLUMN after_bank_code;

ALTER TABLE nv_withdrawal
    DROP COLUMN bank_code;

ALTER TABLE nv_payment_bank
    DROP INDEX uk_payment_bank_code,
    DROP COLUMN bank_code,
    DROP COLUMN channel_tags;
-- END PAYMENT BANK MIGRATION

-- BEGIN PAYMENT BANK PAGINATION PERMISSION MIGRATION
CREATE TEMPORARY TABLE payment_bank_pagination_permission_seed (
    code varchar(320) NOT NULL PRIMARY KEY,
    target_identifier varchar(500) NOT NULL,
    role_code varchar(320) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO payment_bank_pagination_permission_seed (
    code, target_identifier, role_code
) VALUES
    ('POST:/payment-bank/enabled/page',
     '/payment-bank/enabled/page', 'customer'),
    ('POST:/payment-bank/page',
     '/payment-bank/page', 'finance:manager');

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.code,
       seed.target_identifier, 'POST', 0, 1
FROM payment_bank_pagination_permission_seed seed
WHERE NOT EXISTS (
    SELECT 1
    FROM az_permission permission
    WHERE permission.code = seed.code
);

UPDATE az_permission permission
JOIN payment_bank_pagination_permission_seed seed
  ON seed.code = permission.code
SET permission.del = 0,
    permission.name = seed.code,
    permission.target_identifier = seed.target_identifier,
    permission.target_qualifier = 'POST',
    permission.public_access = 0,
    permission.built_in = 1,
    permission.update_time = UTC_TIMESTAMP(6);

-- Preserve any existing role assignments while replacing the Customer route.
INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL,
       old_binding.role_id, new_permission.id
FROM az_role_permission old_binding
JOIN az_permission old_permission
  ON old_permission.id = old_binding.permission_id
 AND old_permission.code = 'POST:/payment-bank/enabled'
JOIN az_permission new_permission
  ON new_permission.code = 'POST:/payment-bank/enabled/page'
WHERE old_binding.del = 0
  AND NOT EXISTS (
      SELECT 1
      FROM az_role_permission existing_binding
      WHERE existing_binding.role_id = old_binding.role_id
        AND existing_binding.permission_id = new_permission.id
        AND existing_binding.del = 0
  );

-- The Admin page now uses the paginated endpoint. Keep the list permission for
-- selectors, and grant the page endpoint to every role that could read the list.
INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL,
       old_binding.role_id, new_permission.id
FROM az_role_permission old_binding
JOIN az_permission old_permission
  ON old_permission.id = old_binding.permission_id
 AND old_permission.code = 'POST:/payment-bank/list'
JOIN az_permission new_permission
  ON new_permission.code = 'POST:/payment-bank/page'
WHERE old_binding.del = 0
  AND NOT EXISTS (
      SELECT 1
      FROM az_role_permission existing_binding
      WHERE existing_binding.role_id = old_binding.role_id
        AND existing_binding.permission_id = new_permission.id
        AND existing_binding.del = 0
  );

-- Ensure the owning roles receive the two new endpoints even if a historical
-- installation did not have the expected old Customer binding.
INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
FROM payment_bank_pagination_permission_seed seed
JOIN az_role role
  ON role.code = seed.role_code
 AND role.del = 0
JOIN az_permission permission
  ON permission.code = seed.code
 AND permission.del = 0
WHERE NOT EXISTS (
    SELECT 1
    FROM az_role_permission existing_binding
    WHERE existing_binding.role_id = role.id
      AND existing_binding.permission_id = permission.id
      AND existing_binding.del = 0
);

UPDATE az_role_permission old_binding
JOIN az_permission old_permission
  ON old_permission.id = old_binding.permission_id
 AND old_permission.code = 'POST:/payment-bank/enabled'
SET old_binding.del = 1,
    old_binding.update_time = UTC_TIMESTAMP(6)
WHERE old_binding.del = 0;

UPDATE az_permission
SET del = 1,
    update_time = UTC_TIMESTAMP(6)
WHERE code = 'POST:/payment-bank/enabled'
  AND del = 0;

DROP TEMPORARY TABLE payment_bank_pagination_permission_seed;
-- END PAYMENT BANK PAGINATION PERMISSION MIGRATION
