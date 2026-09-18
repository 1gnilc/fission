-- Deposit configuration, business records, provider transactions, and callback logs.
-- Depends on scripts 01 through 12.

SET NAMES utf8mb4;

ALTER TABLE nv_setting_log
    MODIFY old_value varchar(4000) DEFAULT NULL COMMENT '变更前规范值；首次创建时为空';

CREATE TABLE IF NOT EXISTS nv_payment_channel (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Payment Channel ID',
    del tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标记',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    title varchar(100) NOT NULL COMMENT 'Payment Channel Title',
    provider varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT 'Payment Provider',
    provider_channel_code varchar(191) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL COMMENT 'Provider Channel Code',
    mch_id varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT 'Merchant ID',
    app_id varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL
        COMMENT 'Provider App ID',
    collection_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin NOT NULL COMMENT 'Collection Endpoint',
    collection_secret varchar(512) NOT NULL COMMENT 'Collection Secret',
    transfer_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin NOT NULL COMMENT 'Transfer Endpoint',
    transfer_secret varchar(512) NOT NULL COMMENT 'Transfer Secret',
    collection_order_query_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL COMMENT 'Collection Order Query Endpoint',
    collection_order_query_secret varchar(512) DEFAULT NULL
        COMMENT 'Collection Order Query Secret',
    transfer_order_query_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL COMMENT 'Transfer Order Query Endpoint',
    transfer_order_query_secret varchar(512) DEFAULT NULL
        COMMENT 'Transfer Order Query Secret',
    mch_balance_query_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL COMMENT 'Mch Balance Query Endpoint',
    mch_balance_query_secret varchar(512) DEFAULT NULL
        COMMENT 'Mch Balance Query Secret',
    bank_list_query_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL COMMENT 'Bank List Query Endpoint',
    bank_list_query_secret varchar(512) DEFAULT NULL COMMENT 'Bank List Query Secret',
    priority int NOT NULL DEFAULT '0' COMMENT 'Payment Channel Priority',
    enabled tinyint(1) NOT NULL DEFAULT '1' COMMENT '启用状态',
    available_balance decimal(23,6) DEFAULT NULL
        COMMENT '最近一次成功查询的 Mch Available Balance',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_channel_provider_code (provider, provider_channel_code),
    UNIQUE KEY uk_payment_channel_provider_app (provider, app_id),
    KEY idx_payment_channel_enabled (enabled),
    CONSTRAINT ck_payment_channel_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay')
    ),
    CONSTRAINT ck_payment_channel_provider_configuration CHECK (
        (provider = 'shpay' AND provider_channel_code IS NULL
            AND app_id IS NOT NULL)
        OR (provider <> 'shpay' AND provider_channel_code IS NOT NULL
            AND app_id IS NULL)
    ),
    CONSTRAINT ck_payment_channel_collection_order_query CHECK (
        (collection_order_query_endpoint IS NULL
            AND collection_order_query_secret IS NULL)
        OR (collection_order_query_endpoint IS NOT NULL
            AND collection_order_query_secret IS NOT NULL)
    ),
    CONSTRAINT ck_payment_channel_transfer_order_query CHECK (
        (transfer_order_query_endpoint IS NULL
            AND transfer_order_query_secret IS NULL)
        OR (transfer_order_query_endpoint IS NOT NULL
            AND transfer_order_query_secret IS NOT NULL)
    ),
    CONSTRAINT ck_payment_channel_mch_balance_query CHECK (
        (mch_balance_query_endpoint IS NULL
            AND mch_balance_query_secret IS NULL)
        OR (mch_balance_query_endpoint IS NOT NULL
            AND mch_balance_query_secret IS NOT NULL)
    ),
    CONSTRAINT ck_payment_channel_bank_list_query CHECK (
        (bank_list_query_endpoint IS NULL AND bank_list_query_secret IS NULL)
        OR (bank_list_query_endpoint IS NOT NULL AND bank_list_query_secret IS NOT NULL)
    ),
    CONSTRAINT ck_payment_channel_priority CHECK (
        priority >= 0
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Payment Channel';

CREATE TABLE IF NOT EXISTS nv_deposit_amount_option (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Deposit Amount Option ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    amount decimal(23,6) NOT NULL COMMENT 'Deposit Principal',
    gift decimal(23,6) NOT NULL DEFAULT '0.000000' COMMENT 'Deposit Gift',
    PRIMARY KEY (id),
    UNIQUE KEY uk_deposit_amount_option_amount (amount),
    CONSTRAINT ck_deposit_amount_option_amount CHECK (amount > 0),
    CONSTRAINT ck_deposit_amount_option_gift CHECK (gift >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Deposit Amount Option';

INSERT INTO nv_deposit_amount_option (create_time, amount, gift)
SELECT UTC_TIMESTAMP(6), source.amount, 0.00
FROM (
    SELECT 3000.00 AS amount UNION ALL
    SELECT 10000.00 UNION ALL
    SELECT 30000.00 UNION ALL
    SELECT 90000.00 UNION ALL
    SELECT 250000.00 UNION ALL
    SELECT 800000.00 UNION ALL
    SELECT 2000000.00 UNION ALL
    SELECT 3000000.00 UNION ALL
    SELECT 4000000.00 UNION ALL
    SELECT 5000000.00
) source
WHERE NOT EXISTS (
    SELECT 1
      FROM nv_deposit_amount_option configured
     WHERE configured.amount = source.amount
);

CREATE TABLE IF NOT EXISTS nv_deposit (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Deposit ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    customer_id bigint NOT NULL COMMENT 'Customer ID',
    principal decimal(23,6) NOT NULL COMMENT 'Deposit Principal 快照',
    gift decimal(23,6) NOT NULL COMMENT 'Deposit Gift 快照',
    paid_amount decimal(23,6) NOT NULL DEFAULT '0.000000'
        COMMENT '累计已应用 Collection 金额',
    status varchar(16) NOT NULL COMMENT 'PENDING、PAID 或 CANCELLED',
    paid_time datetime(6) DEFAULT NULL COMMENT '完成时间（UTC）',
    PRIMARY KEY (id),
    KEY idx_deposit_customer_created (customer_id, create_time, id),
    KEY idx_deposit_status (status),
    CONSTRAINT ck_deposit_principal CHECK (principal > 0),
    CONSTRAINT ck_deposit_gift CHECK (gift >= 0),
    CONSTRAINT ck_deposit_paid_amount CHECK (paid_amount >= 0),
    CONSTRAINT ck_deposit_status CHECK (status IN ('PENDING', 'PAID', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Customer Deposit';

CREATE TABLE IF NOT EXISTS nv_payment_transaction (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Payment Transaction ID',
    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
    type varchar(16) NOT NULL COMMENT 'DEPOSIT 或 WITHDRAWAL',
    ref_id bigint NOT NULL COMMENT '业务记录 ID',
    operation varchar(16) NOT NULL COMMENT 'COLLECTION 或 TRANSFER',
    transaction_no varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT 'Payment Transaction Number',
    status varchar(16) NOT NULL COMMENT
        'IN_PROGRESS、COMPLETED、FAILED 或 CLOSED',
    amount decimal(23,6) NOT NULL COMMENT 'Payment Transaction Amount',
    initiated_at datetime(6) NOT NULL COMMENT '发起时间（UTC，整秒）',
    provider_transaction_no varchar(191) DEFAULT NULL
        COMMENT 'Provider Transaction Number',
    checkout_url varchar(2048) DEFAULT NULL COMMENT 'Collection Checkout URL',
    collection_redirect_url varchar(2048) DEFAULT NULL
        COMMENT 'Collection Redirect URL',
    callback_url varchar(2048) NOT NULL COMMENT 'Provider Callback URL',
    payment_channel_id bigint DEFAULT NULL COMMENT 'Payment Channel ID snapshot',
    channel_title varchar(100) NOT NULL COMMENT 'Payment Channel Title snapshot',
    provider varchar(32) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL
        COMMENT 'Payment Provider snapshot',
    provider_channel_code varchar(191) DEFAULT NULL
        COMMENT 'Provider Channel Code snapshot',
    app_id varchar(191) DEFAULT NULL COMMENT 'Provider App ID snapshot',
    provider_bank_code varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin
        DEFAULT NULL COMMENT 'Provider Bank Code snapshot for Transfer',
    mch_id varchar(191) DEFAULT NULL COMMENT 'Merchant ID snapshot',
    endpoint varchar(2048) DEFAULT NULL COMMENT 'Operation-selected Endpoint snapshot',
    secret varchar(4000) DEFAULT NULL COMMENT 'Operation-selected Secret snapshot',
    completion_source varchar(16) DEFAULT NULL COMMENT 'PROVIDER 或 ADMIN',
    completion_admin_id bigint DEFAULT NULL COMMENT '人工对账 Admin User ID',
    completion_time datetime(6) DEFAULT NULL COMMENT '完成时间（UTC）',
    completion_reason varchar(500) DEFAULT NULL COMMENT '人工完成或对账原因',
    error_msg varchar(500) DEFAULT NULL
        COMMENT '脱敏 Transfer Initiation 错误',
    request_data mediumtext DEFAULT NULL
        COMMENT '最近一次 Provider 同步请求原始 Body',
    response_data mediumtext DEFAULT NULL
        COMMENT '最近一次 Provider 同步响应原始 Body',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_transaction_no (transaction_no),
    KEY idx_payment_reference_status (type, ref_id, status, id),
    KEY idx_payment_reference_created (type, ref_id, create_time, id),
    KEY idx_payment_created (create_time, id),
    KEY idx_payment_status (status),
    KEY idx_payment_provider_transaction_no (provider_transaction_no, id),
    KEY idx_payment_initiated (initiated_at, id),
    CONSTRAINT ck_payment_type_operation CHECK (
        (type = 'DEPOSIT' AND operation = 'COLLECTION')
        OR (type = 'WITHDRAWAL' AND operation = 'TRANSFER')
    ),
    CONSTRAINT ck_payment_status CHECK (
        status IN ('IN_PROGRESS', 'COMPLETED', 'FAILED', 'CLOSED')
    ),
    CONSTRAINT ck_payment_transaction_provider CHECK (
        provider IS NULL OR provider IN ('nekpay', 'watchpay', 'suppay', 'shpay', 'kakapay')
    ),
    CONSTRAINT ck_payment_amount CHECK (amount > 0),
    CONSTRAINT ck_payment_snapshot CHECK (
        (
            payment_channel_id IS NULL AND provider IS NULL
            AND provider_channel_code IS NULL AND app_id IS NULL
            AND mch_id IS NULL
            AND endpoint IS NULL AND secret IS NULL
        ) OR (
            payment_channel_id IS NOT NULL AND provider IS NOT NULL
            AND mch_id IS NOT NULL
            AND endpoint IS NOT NULL AND secret IS NOT NULL
        )
    ),
    CONSTRAINT ck_payment_snapshot_provider_configuration CHECK (
        provider IS NULL
        OR (provider = 'shpay' AND provider_channel_code IS NULL
            AND app_id IS NOT NULL)
        OR (provider <> 'shpay' AND provider_channel_code IS NOT NULL
            AND app_id IS NULL)
    ),
    CONSTRAINT ck_payment_active_snapshot CHECK (
        status <> 'IN_PROGRESS' OR payment_channel_id IS NOT NULL
    ),
    CONSTRAINT ck_payment_provider_bank_code CHECK (
        (operation = 'COLLECTION' AND provider_bank_code IS NULL)
        OR (operation = 'TRANSFER' AND provider_bank_code IS NOT NULL)
    ),
    CONSTRAINT ck_payment_source CHECK (
        completion_source IS NULL OR completion_source IN ('PROVIDER', 'ADMIN')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Payment Transaction';

CREATE TABLE IF NOT EXISTS nv_payment_sub_transaction (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Payment Sub-Transaction ID',
    create_time datetime(6) NOT NULL COMMENT '应用时间（UTC）',
    transaction_no varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT 'Payment Transaction Number',
    payment_type varchar(16) DEFAULT NULL COMMENT 'INITIAL、REPEAT；Transfer 为空',
    outcome varchar(16) NOT NULL COMMENT 'SUCCEEDED 或 FAILED',
    payment_no varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin
        DEFAULT NULL COMMENT 'Provider Payment Number',
    amount decimal(23,6) NOT NULL COMMENT '实际支付或 Transfer 金额',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_sub_transaction_payment_no
        (transaction_no, payment_no),
    KEY idx_payment_sub_transaction_created
        (transaction_no, create_time, id),
    KEY idx_payment_sub_transaction_statistics
        (outcome, payment_type, create_time, transaction_no, id),
    CONSTRAINT ck_payment_sub_transaction_type CHECK (
        payment_type IS NULL OR payment_type IN ('INITIAL', 'REPEAT')
    ),
    CONSTRAINT ck_payment_sub_transaction_outcome CHECK (
        outcome IN ('SUCCEEDED', 'FAILED')
    ),
    CONSTRAINT ck_payment_sub_transaction_amount CHECK (amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Payment Sub-Transaction';

CREATE TABLE IF NOT EXISTS nv_provider_callback_log (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Provider Callback Log ID',
    create_time datetime(6) NOT NULL COMMENT '接收时间（UTC）',
    payment_transaction_id bigint NOT NULL COMMENT 'Payment Transaction database ID',
    payment_sub_transaction_id bigint DEFAULT NULL
        COMMENT 'Payment Sub-Transaction database ID',
    transaction_no varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT 'Payment Transaction Number',
    payload mediumtext NOT NULL COMMENT '最多 64 KiB 的脱敏 Callback Payload',
    content_type varchar(191) DEFAULT NULL COMMENT 'Callback Content-Type',
    result varchar(32) NOT NULL COMMENT 'Provider Callback Log Result',
    message varchar(500) NOT NULL COMMENT '稳定诊断消息',
    http_status int NOT NULL COMMENT '返回给 Provider 的 HTTP 状态',
    truncated tinyint(1) NOT NULL DEFAULT '0' COMMENT '请求体是否截断',
    PRIMARY KEY (id),
    KEY idx_callback_transaction (payment_transaction_id),
    KEY idx_callback_sub_transaction (payment_sub_transaction_id),
    KEY idx_callback_received (create_time, id),
    CONSTRAINT ck_provider_callback_result CHECK (
        result IN (
            'APPLIED', 'RECORDED', 'DUPLICATE', 'INVALID',
            'CONFLICT', 'PROCESSING_FAILED'
        )
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Provider Callback Log';
