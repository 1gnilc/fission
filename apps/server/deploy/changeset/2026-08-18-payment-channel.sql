-- Payment Channel + NekPay Collection/Transfer incremental migration.
-- Apply once during a maintenance window to a database created by the
-- pre-2026-08-18 deployment SQL. Take a recoverable database backup first.

SET NAMES utf8mb4;

DROP PROCEDURE IF EXISTS validate_payment_channel_migration;
DELIMITER //
CREATE PROCEDURE validate_payment_channel_migration()
BEGIN
    IF EXISTS (SELECT 1 FROM nv_deposit WHERE status = 'PENDING') THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Migration blocked: PENDING Deposit exists';
    END IF;

    IF EXISTS (
        SELECT 1 FROM nv_payment_transaction WHERE status = 'IN_PROGRESS'
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Migration blocked: IN_PROGRESS Payment Transaction exists';
    END IF;

    IF EXISTS (
        SELECT 1
          FROM nv_deposit deposit_record
          LEFT JOIN nv_payment_transaction payment
            ON payment.deposit_id = deposit_record.id
         WHERE payment.id IS NULL
            OR NOT (
                (deposit_record.status = 'PAID' AND payment.status = 'COMPLETED')
                OR (deposit_record.status = 'CANCELLED' AND payment.status = 'CLOSED')
            )
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Migration blocked: Deposit and Payment Transaction state mismatch';
    END IF;
END//
DELIMITER ;

CALL validate_payment_channel_migration();
DROP PROCEDURE validate_payment_channel_migration;

DROP TRIGGER IF EXISTS nv_payment_callback_log_reject_update;
DROP TRIGGER IF EXISTS nv_payment_callback_log_reject_delete;

RENAME TABLE nv_deposit_channel TO nv_payment_channel;
TRUNCATE TABLE nv_payment_channel;

ALTER TABLE nv_payment_channel
    DROP INDEX uk_deposit_channel_name,
    DROP INDEX uk_deposit_channel_gateway_code,
    DROP INDEX idx_deposit_channel_status,
    DROP CHECK ck_deposit_channel_range,
    DROP COLUMN gateway_hash,
    DROP COLUMN name,
    DROP COLUMN gateway,
    CHANGE COLUMN code provider_channel_code varchar(191)
        CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT 'Provider Channel Code',
    DROP COLUMN secret,
    DROP COLUMN min_amount,
    DROP COLUMN max_amount,
    CHANGE COLUMN status enabled tinyint(1) NOT NULL DEFAULT 1
        COMMENT '启用状态',
    ADD COLUMN provider varchar(32) CHARACTER SET ascii COLLATE ascii_bin
        NOT NULL COMMENT 'Payment Provider' AFTER title,
    ADD COLUMN mch_id varchar(191) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin NOT NULL COMMENT 'Merchant ID'
        AFTER provider_channel_code,
    ADD COLUMN collection_endpoint varchar(2048) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin NOT NULL COMMENT 'Collection Endpoint' AFTER mch_id,
    ADD COLUMN collection_secret varchar(4000) NOT NULL
        COMMENT 'Collection Secret' AFTER collection_endpoint,
    ADD COLUMN transfer_endpoint varchar(2048) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin NOT NULL COMMENT 'Transfer Endpoint'
        AFTER collection_secret,
    ADD COLUMN transfer_secret varchar(4000) NOT NULL
        COMMENT 'Transfer Secret' AFTER transfer_endpoint,
    ADD UNIQUE KEY uk_payment_channel_provider_code (
        provider, provider_channel_code
    ),
    ADD KEY idx_payment_channel_enabled (enabled),
    ADD CONSTRAINT ck_payment_channel_provider CHECK (provider IN ('nekpay')),
    COMMENT = 'Payment Channel';

ALTER TABLE nv_payment_channel
    MODIFY COLUMN id bigint NOT NULL AUTO_INCREMENT COMMENT 'Payment Channel ID',
    MODIFY COLUMN title varchar(100) NOT NULL COMMENT 'Payment Channel Title';

ALTER TABLE nv_payment_transaction
    DROP INDEX uk_payment_txn_id,
    DROP INDEX uk_payment_deposit,
    DROP CHECK ck_payment_status,
    DROP CHECK ck_payment_source,
    CHANGE COLUMN deposit_id ref_id bigint NOT NULL COMMENT '业务记录 ID',
    CHANGE COLUMN txn_id transaction_no varchar(32)
        CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT 'Payment Transaction Number',
    CHANGE COLUMN channel_id payment_channel_id bigint DEFAULT NULL
        COMMENT 'Payment Channel ID snapshot',
    CHANGE COLUMN pay_url checkout_url varchar(2048) DEFAULT NULL
        COMMENT 'Collection Checkout URL',
    CHANGE COLUMN redirect_url collection_redirect_url varchar(2048) DEFAULT NULL
        COMMENT 'Collection Redirect URL',
    CHANGE COLUMN source completion_source varchar(16) DEFAULT NULL
        COMMENT 'PROVIDER 或 ADMIN',
    CHANGE COLUMN admin_reason completion_reason varchar(500) DEFAULT NULL
        COMMENT '人工完成或对账原因',
    MODIFY COLUMN status varchar(16) NOT NULL
        COMMENT 'IN_PROGRESS、COMPLETED、FAILED 或 CLOSED',
    MODIFY COLUMN secret varchar(4000) DEFAULT NULL
        COMMENT 'Operation-selected Secret snapshot',
    ADD COLUMN type varchar(16) DEFAULT NULL COMMENT 'DEPOSIT 或 WITHDRAWAL'
        AFTER update_time,
    ADD COLUMN operation varchar(16) DEFAULT NULL
        COMMENT 'COLLECTION 或 TRANSFER' AFTER ref_id,
    ADD COLUMN amount decimal(19,2) DEFAULT NULL
        COMMENT 'Payment Transaction Amount' AFTER status,
    ADD COLUMN initiated_at datetime(6) DEFAULT NULL
        COMMENT '发起时间（UTC，整秒）' AFTER amount,
    ADD COLUMN provider_transaction_no varchar(191) DEFAULT NULL
        COMMENT 'Provider Transaction Number' AFTER initiated_at,
    ADD COLUMN provider varchar(32) CHARACTER SET ascii COLLATE ascii_bin
        DEFAULT NULL COMMENT 'Payment Provider snapshot' AFTER channel_title,
    ADD COLUMN provider_channel_code varchar(191) DEFAULT NULL
        COMMENT 'Provider Channel Code snapshot' AFTER provider,
    ADD COLUMN mch_id varchar(191) DEFAULT NULL
        COMMENT 'Merchant ID snapshot' AFTER provider_channel_code,
    ADD COLUMN endpoint varchar(2048) DEFAULT NULL
        COMMENT 'Operation-selected Endpoint snapshot' AFTER mch_id,
    ADD COLUMN completion_admin_id bigint DEFAULT NULL
        COMMENT '人工对账 Admin User ID' AFTER completion_source;

UPDATE nv_payment_transaction payment
JOIN nv_deposit deposit_record ON deposit_record.id = payment.ref_id
   SET payment.type = 'DEPOSIT',
       payment.operation = 'COLLECTION',
       payment.amount = deposit_record.principal,
       payment.initiated_at = payment.create_time
           - INTERVAL MICROSECOND(payment.create_time) MICROSECOND,
       payment.payment_channel_id = NULL,
       payment.provider = NULL,
       payment.provider_channel_code = NULL,
       payment.mch_id = NULL,
       payment.endpoint = NULL,
       payment.secret = NULL;

ALTER TABLE nv_payment_transaction
    MODIFY COLUMN type varchar(16) NOT NULL COMMENT 'DEPOSIT 或 WITHDRAWAL',
    MODIFY COLUMN operation varchar(16) NOT NULL
        COMMENT 'COLLECTION 或 TRANSFER',
    MODIFY COLUMN amount decimal(19,2) NOT NULL
        COMMENT 'Payment Transaction Amount',
    MODIFY COLUMN initiated_at datetime(6) NOT NULL
        COMMENT '发起时间（UTC，整秒）',
    DROP COLUMN channel_name,
    DROP COLUMN gateway,
    DROP COLUMN code,
    ADD UNIQUE KEY uk_payment_transaction_no (transaction_no),
    ADD UNIQUE KEY uk_payment_transaction_ref (type, ref_id),
    ADD CONSTRAINT ck_payment_type_operation CHECK (
        (type = 'DEPOSIT' AND operation = 'COLLECTION')
        OR (type = 'WITHDRAWAL' AND operation = 'TRANSFER')
    ),
    ADD CONSTRAINT ck_payment_status CHECK (
        status IN ('IN_PROGRESS', 'COMPLETED', 'FAILED', 'CLOSED')
    ),
    ADD CONSTRAINT ck_payment_amount CHECK (amount > 0),
    ADD CONSTRAINT ck_payment_snapshot CHECK (
        (
            payment_channel_id IS NULL AND provider IS NULL
            AND provider_channel_code IS NULL AND mch_id IS NULL
            AND endpoint IS NULL AND secret IS NULL
        ) OR (
            payment_channel_id IS NOT NULL AND provider IS NOT NULL
            AND provider_channel_code IS NOT NULL AND mch_id IS NOT NULL
            AND endpoint IS NOT NULL AND secret IS NOT NULL
        )
    ),
    ADD CONSTRAINT ck_payment_active_snapshot CHECK (
        status <> 'IN_PROGRESS' OR payment_channel_id IS NOT NULL
    ),
    ADD CONSTRAINT ck_payment_source CHECK (
        completion_source IS NULL OR completion_source IN ('PROVIDER', 'ADMIN')
    ),
    COMMENT = 'Payment Transaction';

ALTER TABLE nv_deposit
    DROP INDEX uk_deposit_txn_id,
    DROP COLUMN txn_id,
    DROP COLUMN channel_id,
    DROP COLUMN channel_title;

RENAME TABLE nv_payment_callback_log TO nv_provider_callback_log;

ALTER TABLE nv_provider_callback_log
    CHANGE COLUMN txn_id transaction_no varchar(32)
        CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT 'Payment Transaction Number',
    CHANGE COLUMN raw_body payload mediumtext NOT NULL
        COMMENT '最多 64 KiB 的脱敏 Callback Payload',
    ADD COLUMN content_type varchar(191) DEFAULT NULL
        COMMENT 'Callback Content-Type' AFTER payload;

UPDATE nv_provider_callback_log
   SET result = CASE result
       WHEN 'COMPLETED' THEN 'APPLIED'
       WHEN 'DUPLICATE' THEN 'DUPLICATE'
       WHEN 'REJECTED' THEN 'INVALID'
       ELSE 'PROCESSING_FAILED'
   END;

ALTER TABLE nv_provider_callback_log
    ADD CONSTRAINT ck_provider_callback_result CHECK (
        result IN (
            'APPLIED', 'DUPLICATE', 'INVALID',
            'OUTCOME_CONFLICT', 'PROCESSING_FAILED'
        )
    ),
    COMMENT = '不可变 Provider Callback Log';

CREATE TRIGGER nv_provider_callback_log_reject_update
BEFORE UPDATE ON nv_provider_callback_log
FOR EACH ROW SIGNAL SQLSTATE '45000'
SET MESSAGE_TEXT = 'Provider Callback Logs are immutable';

CREATE TRIGGER nv_provider_callback_log_reject_delete
BEFORE DELETE ON nv_provider_callback_log
FOR EACH ROW SIGNAL SQLSTATE '45000'
SET MESSAGE_TEXT = 'Provider Callback Logs are immutable';

TRUNCATE TABLE nv_withdrawal_account;

RENAME TABLE nv_withdrawal_bank TO nv_payment_bank;
TRUNCATE TABLE nv_payment_bank;

ALTER TABLE nv_payment_bank
    DROP INDEX uk_withdrawal_bank_code,
    DROP INDEX idx_withdrawal_bank_status,
    CHANGE COLUMN code bank_code varchar(191)
        CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT 'Bank Code',
    CHANGE COLUMN status enabled tinyint(1) NOT NULL DEFAULT 1
        COMMENT '是否可用于新 Withdrawal',
    ADD COLUMN provider varchar(32) CHARACTER SET ascii COLLATE ascii_bin
        NOT NULL COMMENT 'Payment Provider' AFTER update_time,
    ADD COLUMN provider_channel_code varchar(191) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin NOT NULL COMMENT 'Provider Channel Code'
        AFTER provider,
    ADD UNIQUE KEY uk_payment_bank_route (
        provider, provider_channel_code, bank_code
    ),
    ADD KEY idx_payment_bank_enabled (enabled),
    ADD CONSTRAINT ck_payment_bank_provider CHECK (provider IN ('nekpay')),
    COMMENT = 'Payment Bank';

ALTER TABLE nv_payment_bank
    MODIFY COLUMN id bigint NOT NULL AUTO_INCREMENT COMMENT 'Payment Bank ID',
    MODIFY COLUMN name varchar(100) NOT NULL COMMENT 'Bank Name';

ALTER TABLE nv_withdrawal_account
    DROP INDEX uk_withdrawal_account_identity,
    DROP INDEX idx_withdrawal_account_bank,
    CHANGE COLUMN holder account_holder varchar(100) NOT NULL
        COMMENT 'Account Holder',
    DROP COLUMN bank_code,
    ADD COLUMN payment_bank_id bigint NOT NULL COMMENT 'Payment Bank ID'
        AFTER customer_id,
    ADD UNIQUE KEY uk_withdrawal_account_identity (
        payment_bank_id, account_number
    ),
    ADD KEY idx_withdrawal_account_bank (payment_bank_id);

ALTER TABLE nv_withdrawal
    DROP CHECK ck_withdrawal_status,
    CHANGE COLUMN holder account_holder varchar(100) NOT NULL
        COMMENT 'Account Holder snapshot',
    CHANGE COLUMN admin_remark remark varchar(500) DEFAULT NULL
        COMMENT 'Admin internal remark',
    MODIFY COLUMN paid_time datetime(6) DEFAULT NULL
        COMMENT 'Transfer 完成时间（UTC）',
    MODIFY COLUMN net_amount decimal(19,2) NOT NULL
        COMMENT 'Withdrawal Net Amount snapshot',
    MODIFY COLUMN status varchar(32) NOT NULL COMMENT
        'PENDING、APPROVED、TRANSFERRING、REJECTED、PAID 或 TRANSFER_FAILED',
    ADD COLUMN provider varchar(32) CHARACTER SET ascii COLLATE ascii_bin
        DEFAULT NULL COMMENT 'Payment Provider snapshot' AFTER customer_id,
    ADD COLUMN provider_channel_code varchar(191) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL COMMENT 'Provider Channel Code snapshot'
        AFTER provider,
    ADD COLUMN error_msg varchar(500) DEFAULT NULL
        COMMENT '脱敏 Transfer Initiation 错误' AFTER remark;

UPDATE nv_withdrawal
   SET provider = 'nekpay',
       provider_channel_code = '520';

ALTER TABLE nv_withdrawal
    MODIFY COLUMN provider varchar(32) CHARACTER SET ascii COLLATE ascii_bin
        NOT NULL COMMENT 'Payment Provider snapshot',
    MODIFY COLUMN provider_channel_code varchar(191) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin NOT NULL COMMENT 'Provider Channel Code snapshot',
    DROP COLUMN withdrawal_account_id,
    ADD CONSTRAINT ck_withdrawal_provider CHECK (provider IN ('nekpay')),
    ADD CONSTRAINT ck_withdrawal_status CHECK (
        status IN (
            'PENDING', 'APPROVED', 'TRANSFERRING',
            'REJECTED', 'PAID', 'TRANSFER_FAILED'
        )
    );

-- Rename the existing RBAC resources so their role bindings remain attached.
UPDATE az_permission
   SET code = 'POST:/provider-callback/collection/{transactionNo}',
       name = 'POST:/provider-callback/collection/{transactionNo}',
       target_identifier = '/provider-callback/collection/{transactionNo}',
       update_time = UTC_TIMESTAMP(6)
 WHERE code = 'POST:/payment/callback/{txnId}';

UPDATE az_permission
   SET code = REPLACE(code, '{txnId}', '{transactionNo}'),
       name = REPLACE(name, '{txnId}', '{transactionNo}'),
       target_identifier = REPLACE(
           target_identifier, '{txnId}', '{transactionNo}'
       ),
       update_time = UTC_TIMESTAMP(6)
 WHERE code IN (
    'POST:/deposit/info/{txnId}',
    'POST:/deposit/continue/{txnId}',
    'POST:/deposit-admin/info/{txnId}',
    'POST:/deposit-admin/complete/{txnId}'
 );

UPDATE az_permission
   SET code = REPLACE(code, '/deposit-channel/', '/payment-channel/'),
       name = REPLACE(name, '/deposit-channel/', '/payment-channel/'),
       target_identifier = REPLACE(
           target_identifier, '/deposit-channel/', '/payment-channel/'
       ),
       update_time = UTC_TIMESTAMP(6)
 WHERE code IN (
    'POST:/deposit-channel/list',
    'POST:/deposit-channel/create'
 );

UPDATE az_permission
   SET code = 'POST:/payment-channel/info/{id}',
       name = 'POST:/payment-channel/info/{id}',
       target_identifier = '/payment-channel/info/{id}',
       update_time = UTC_TIMESTAMP(6)
 WHERE code = 'POST:/deposit-channel/info/{channelId}';

UPDATE az_permission
   SET code = 'POST:/payment-channel/update/{id}',
       name = 'POST:/payment-channel/update/{id}',
       target_identifier = '/payment-channel/update/{id}',
       update_time = UTC_TIMESTAMP(6)
 WHERE code = 'POST:/deposit-channel/update/{channelId}';

UPDATE az_permission
   SET code = REPLACE(code, '/withdrawal-bank/', '/payment-bank/'),
       name = REPLACE(name, '/withdrawal-bank/', '/payment-bank/'),
       target_identifier = REPLACE(
           target_identifier, '/withdrawal-bank/', '/payment-bank/'
       ),
       update_time = UTC_TIMESTAMP(6)
 WHERE code IN (
    'POST:/withdrawal-bank/enabled',
    'POST:/withdrawal-bank/list',
    'POST:/withdrawal-bank/create',
    'POST:/withdrawal-bank/update/{id}'
 );

UPDATE az_permission
   SET code = REPLACE(
           code, '/payment-callback-log/', '/provider-callback-log/'
       ),
       name = REPLACE(
           name, '/payment-callback-log/', '/provider-callback-log/'
       ),
       target_identifier = REPLACE(
           target_identifier,
           '/payment-callback-log/',
           '/provider-callback-log/'
       ),
       update_time = UTC_TIMESTAMP(6)
 WHERE code IN (
    'POST:/payment-callback-log/page',
    'POST:/payment-callback-log/payload/{id}'
 );

UPDATE az_permission
   SET code = 'POST:/withdrawal-admin/initiate-transfer/{id}',
       name = 'POST:/withdrawal-admin/initiate-transfer/{id}',
       target_identifier = '/withdrawal-admin/initiate-transfer/{id}',
       update_time = UTC_TIMESTAMP(6)
 WHERE code = 'POST:/withdrawal-admin/paid/{id}';

UPDATE az_permission
   SET code = 'POST:/withdrawal-admin/confirm-transfer-succeeded/{id}',
       name = 'POST:/withdrawal-admin/confirm-transfer-succeeded/{id}',
       target_identifier = '/withdrawal-admin/confirm-transfer-succeeded/{id}',
       update_time = UTC_TIMESTAMP(6)
 WHERE code = 'POST:/withdrawal-admin/paid/batch';

UPDATE az_permission
   SET del = 1, update_time = UTC_TIMESTAMP(6)
 WHERE code IN (
    'POST:/deposit-channel/remove/{channelId}',
    'POST:/withdrawal-bank/remove/{id}'
 );

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
) VALUES
    (0, UTC_TIMESTAMP(6), NULL,
     'POST:/provider-callback/transfer/{transactionNo}',
     'POST:/provider-callback/transfer/{transactionNo}',
     '/provider-callback/transfer/{transactionNo}', 'POST', 1, 1),
    (0, UTC_TIMESTAMP(6), NULL,
     'POST:/withdrawal-admin/confirm-transfer-failed/{id}',
     'POST:/withdrawal-admin/confirm-transfer-failed/{id}',
     '/withdrawal-admin/confirm-transfer-failed/{id}', 'POST', 0, 1);

INSERT INTO az_role_permission (
    del, create_time, update_time, role_id, permission_id
)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, permission.id
  FROM az_role role
  JOIN az_permission permission
    ON permission.code = 'POST:/withdrawal-admin/confirm-transfer-failed/{id}'
   AND permission.del = 0
 WHERE role.code IN ('finance:manager', 'withdrawal:manager')
   AND role.del = 0
   AND NOT EXISTS (
       SELECT 1
         FROM az_role_permission binding
        WHERE binding.role_id = role.id
          AND binding.permission_id = permission.id
          AND binding.del = 0
   );

UPDATE az_menu
   SET name = 'PaymentChannel',
       path = '/finance/payment-channel',
       component = '/finance/payment-channel/index',
       title = 'menu.finance.paymentChannel.title',
       update_time = UTC_TIMESTAMP(6)
 WHERE name = 'DepositChannel';

UPDATE az_menu
   SET name = 'PaymentChannelCreate',
       access_code = 'finance:payment-channel:create',
       update_time = UTC_TIMESTAMP(6)
 WHERE name = 'DepositChannelCreate';

UPDATE az_menu
   SET name = 'PaymentChannelUpdate',
       access_code = 'finance:payment-channel:update',
       update_time = UTC_TIMESTAMP(6)
 WHERE name = 'DepositChannelUpdate';

UPDATE az_menu
   SET name = 'PaymentBank',
       path = '/finance/payment-bank',
       component = '/finance/payment-bank/index',
       title = 'menu.finance.paymentBank.title',
       update_time = UTC_TIMESTAMP(6)
 WHERE name = 'WithdrawalBank';

UPDATE az_menu
   SET name = 'PaymentBankCreate',
       access_code = 'finance:payment-bank:create',
       update_time = UTC_TIMESTAMP(6)
 WHERE name = 'WithdrawalBankCreate';

UPDATE az_menu
   SET name = 'PaymentBankUpdate',
       access_code = 'finance:payment-bank:update',
       update_time = UTC_TIMESTAMP(6)
 WHERE name = 'WithdrawalBankUpdate';

UPDATE az_menu
   SET name = 'ProviderCallbackLog',
       access_code = 'finance:provider-callback:log',
       title = 'menu.finance.providerCallbackLog',
       update_time = UTC_TIMESTAMP(6)
 WHERE name = 'DepositCallbackLog';

UPDATE az_menu
   SET name = 'ProviderCallbackPayload',
       access_code = 'finance:provider-callback:payload',
       title = 'menu.finance.providerCallbackPayload',
       update_time = UTC_TIMESTAMP(6)
 WHERE name = 'DepositCallbackPayload';

UPDATE az_menu
   SET name = 'WithdrawalTransfer',
       access_code = 'finance:withdrawal:transfer',
       title = 'menu.finance.withdrawal.transfer',
       update_time = UTC_TIMESTAMP(6)
 WHERE name = 'WithdrawalPaid';

UPDATE az_menu
   SET name = 'WithdrawalTransferSucceeded',
       access_code = 'finance:withdrawal:transfer-succeeded',
       title = 'menu.finance.withdrawal.transferSucceeded',
       update_time = UTC_TIMESTAMP(6)
 WHERE name = 'WithdrawalBatchPaid';

UPDATE az_menu
   SET del = 1, update_time = UTC_TIMESTAMP(6)
 WHERE name IN ('DepositChannelRemove', 'WithdrawalBankRemove');

SET @withdrawal_menu_id := (
    SELECT id FROM az_menu WHERE name = 'Withdrawal' AND del = 0 LIMIT 1
);

INSERT INTO az_menu (
    del, create_time, update_time, pid, type, status, access_code, name,
    path, component, affix_tab, hide_in_menu, icon, `order`, title, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, @withdrawal_menu_id, 'button', 1,
       'finance:withdrawal:transfer-failed', 'WithdrawalTransferFailed',
       NULL, NULL, 0, 0, NULL, 5,
       'menu.finance.withdrawal.transferFailed', 1
 WHERE @withdrawal_menu_id IS NOT NULL;

INSERT INTO az_role_menu (del, create_time, update_time, role_id, menu_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, role.id, menu.id
  FROM az_role role
  JOIN az_menu menu
    ON menu.name = 'WithdrawalTransferFailed' AND menu.del = 0
 WHERE role.code IN ('finance:manager', 'withdrawal:manager')
   AND role.del = 0
   AND NOT EXISTS (
       SELECT 1
         FROM az_role_menu binding
        WHERE binding.role_id = role.id
          AND binding.menu_id = menu.id
          AND binding.del = 0
   );

UPDATE sys_i18n
   SET message_key = 'menu.finance.paymentChannel.title',
       i18n_value = CASE locale
           WHEN 'zh-CN' THEN '支付通道'
           WHEN 'ha-NG' THEN 'Hanyoyin biyan kuɗi'
           WHEN 'yo-NG' THEN 'Àwọn ọ̀nà ìsanwó'
           ELSE 'Payment Channels'
       END
 WHERE message_key = 'menu.finance.depositChannel.title';

UPDATE sys_i18n
   SET message_key = 'menu.finance.paymentBank.title',
       i18n_value = CASE locale
           WHEN 'zh-CN' THEN '支付银行'
           WHEN 'ha-NG' THEN 'Bankunan biyan kuɗi'
           WHEN 'yo-NG' THEN 'Àwọn báńkì ìsanwó'
           ELSE 'Payment Banks'
       END
 WHERE message_key = 'menu.finance.withdrawalBank.title';

UPDATE sys_i18n
   SET message_key = 'menu.finance.providerCallbackLog',
       i18n_value = CASE locale
           WHEN 'zh-CN' THEN '提供方回调日志'
           WHEN 'ha-NG' THEN 'Rajistan callback na Provider'
           WHEN 'yo-NG' THEN 'Àkọsílẹ̀ callback Provider'
           ELSE 'Provider callback logs'
       END
 WHERE message_key = 'menu.finance.deposit.callbackLog';

UPDATE sys_i18n
   SET message_key = 'menu.finance.providerCallbackPayload',
       i18n_value = CASE locale
           WHEN 'zh-CN' THEN '提供方回调报文'
           WHEN 'ha-NG' THEN 'Bayanan callback na Provider'
           WHEN 'yo-NG' THEN 'Dátà callback Provider'
           ELSE 'Provider callback payload'
       END
 WHERE message_key = 'menu.finance.deposit.callbackPayload';

UPDATE sys_i18n
   SET message_key = 'menu.finance.withdrawal.transfer',
       i18n_value = CASE locale
           WHEN 'zh-CN' THEN '发起打款'
           WHEN 'ha-NG' THEN 'Fara transfer'
           WHEN 'yo-NG' THEN 'Bẹ̀rẹ̀ transfer'
           ELSE 'Initiate transfer'
       END
 WHERE message_key = 'menu.finance.withdrawal.paid';

UPDATE sys_i18n
   SET message_key = 'menu.finance.withdrawal.transferSucceeded',
       i18n_value = CASE locale
           WHEN 'zh-CN' THEN '确认转账成功'
           WHEN 'ha-NG' THEN 'Tabbatar transfer ya yi nasara'
           WHEN 'yo-NG' THEN 'Jẹ́rìí pé transfer ṣàṣeyọrí'
           ELSE 'Confirm transfer succeeded'
       END
 WHERE message_key = 'menu.finance.withdrawal.batchPaid';

INSERT INTO sys_i18n (
    category, message_key, locale, i18n_value, create_time
) VALUES
    ('admin', 'menu.finance.withdrawal.transferFailed', 'en-US',
     'Confirm transfer failed', UTC_TIMESTAMP(6)),
    ('admin', 'menu.finance.withdrawal.transferFailed', 'zh-CN',
     '确认转账失败', UTC_TIMESTAMP(6)),
    ('admin', 'menu.finance.withdrawal.transferFailed', 'ha-NG',
     'Tabbatar transfer ya gaza', UTC_TIMESTAMP(6)),
    ('admin', 'menu.finance.withdrawal.transferFailed', 'yo-NG',
     'Jẹ́rìí pé transfer kùnà', UTC_TIMESTAMP(6));

-- Populate Payment Bank after this migration with deploy/sql/16_payment_banks.sql.
-- Payment Channel remains empty until an authorized Admin enters the test/real
-- merchant configuration. Secrets are intentionally absent from migration SQL.
