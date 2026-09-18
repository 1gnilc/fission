-- 充值配置、业务记录、支付交易和回调日志。
-- 依赖先执行 01 至 12。

SET NAMES utf8mb4;

ALTER TABLE nv_setting_log
    MODIFY old_value varchar(4000) DEFAULT NULL COMMENT '变更前规范值；首次创建尚不存在的配置时为 NULL';

CREATE TABLE IF NOT EXISTS nv_payment_channel (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '支付通道 ID',
    del tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标记，零表示有效记录',
    create_time datetime(6) NOT NULL COMMENT '记录创建的 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新的 UTC 时间点；尚未更新时可为 NULL',
    title varchar(100) NOT NULL COMMENT '支付通道展示标题',
    provider varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT 'Provider 稳定标识：nekpay、watchpay、suppay、shpay；创建后不可变',
    provider_channel_code varchar(191) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL COMMENT 'Provider 通道代码，Provider 内唯一且创建后不可变；SHPay 为 NULL',
    mch_id varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT 'Provider 分配的商户 ID；SHPay 使用规范正整数文本',
    app_id varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL
        COMMENT 'SHPay 规范正整数应用 ID，Provider 内唯一且创建后不可变；其他 Provider 为 NULL',
    collection_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin NOT NULL COMMENT '当前代收发起 HTTPS 地址',
    collection_secret varchar(512) NOT NULL COMMENT '当前代收签名和验签密钥；不写入对象字符串或普通日志',
    transfer_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin NOT NULL COMMENT '当前代付发起 HTTPS 地址',
    transfer_secret varchar(512) NOT NULL COMMENT '当前代付签名和回调验签密钥；不写入对象字符串或普通日志',
    collection_order_query_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL COMMENT '当前代收订单查询 HTTPS 地址；未配置时为 NULL',
    collection_order_query_secret varchar(512) DEFAULT NULL
        COMMENT '代收订单查询独立密钥；对应查询未配置时为 NULL',
    transfer_order_query_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL COMMENT '当前代付订单查询 HTTPS 地址；未配置时为 NULL',
    transfer_order_query_secret varchar(512) DEFAULT NULL
        COMMENT '代付订单查询独立密钥；对应查询未配置时为 NULL',
    mch_balance_query_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL COMMENT '当前商户余额查询 HTTPS 地址；未配置时为 NULL',
    mch_balance_query_secret varchar(512) DEFAULT NULL
        COMMENT '商户余额查询独立密钥；对应查询未配置时为 NULL',
    priority int NOT NULL DEFAULT '0' COMMENT '当前选项优先级，非负整数且数值越大越靠前；相同值按通道 ID 升序',
    enabled tinyint(1) NOT NULL DEFAULT '1' COMMENT '是否允许选择通道发起新交易：0 否、1 是；禁用不改变已有交易快照',
    available_balance decimal(23,6) DEFAULT NULL
        COMMENT '最近成功查询的商户可用余额，单位 NGN、最多六位有效小数；尚未成功查询为 NULL，不是客户余额',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_channel_provider_code (provider, provider_channel_code),
    UNIQUE KEY uk_payment_channel_provider_app (provider, app_id),
    KEY idx_payment_channel_enabled (enabled),
    CONSTRAINT ck_payment_channel_provider CHECK (
        provider IN ('nekpay', 'watchpay', 'suppay', 'shpay')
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
    CONSTRAINT ck_payment_channel_priority CHECK (
        priority >= 0
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Provider 商户支付通道及当前执行和查询配置';

CREATE TABLE IF NOT EXISTS nv_deposit_amount_option (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '充值金额选项 ID',
    create_time datetime(6) NOT NULL COMMENT '记录创建的 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新的 UTC 时间点；尚未更新时可为 NULL',
    amount decimal(19,2) NOT NULL COMMENT '可选充值本金，单位 NGN，正数且最多两位有效小数',
    gift decimal(19,2) NOT NULL DEFAULT '0.00' COMMENT '该金额选项对应的赠金，单位 NGN，非负且最多两位有效小数',
    PRIMARY KEY (id),
    UNIQUE KEY uk_deposit_amount_option_amount (amount),
    CONSTRAINT ck_deposit_amount_option_amount CHECK (amount > 0),
    CONSTRAINT ck_deposit_amount_option_gift CHECK (gift >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='可选充值本金及其赠金配置';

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
    id bigint NOT NULL AUTO_INCREMENT COMMENT '充值记录 ID',
    create_time datetime(6) NOT NULL COMMENT '记录创建的 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新的 UTC 时间点；尚未更新时可为 NULL',
    customer_id bigint NOT NULL COMMENT '所属客户 ID',
    principal decimal(19,2) NOT NULL COMMENT '充值目标本金快照，单位 NGN、两位小数；作为赠金门槛，不限制实际收款总额',
    gift decimal(19,2) NOT NULL COMMENT '创建充值时冻结的赠金，单位 NGN、两位小数；累计入账首次达到本金时发放一次',
    paid_amount decimal(19,2) NOT NULL DEFAULT '0.00'
        COMMENT '累计已应用的代收入账金额，单位 NGN、两位小数，不含赠金',
    status varchar(16) NOT NULL COMMENT '充值状态：PENDING 待首次成功付款、PAID 已应用首次成功结果、CANCELLED 发起已关闭；PAID 不表示达到本金',
    paid_time datetime(6) DEFAULT NULL COMMENT '首次成功代收结果应用的 UTC 时间点；尚未成功时为 NULL',
    PRIMARY KEY (id),
    KEY idx_deposit_customer_created (customer_id, create_time, id),
    KEY idx_deposit_status (status),
    CONSTRAINT ck_deposit_principal CHECK (principal > 0),
    CONSTRAINT ck_deposit_gift CHECK (gift >= 0),
    CONSTRAINT ck_deposit_paid_amount CHECK (paid_amount >= 0),
    CONSTRAINT ck_deposit_status CHECK (status IN ('PENDING', 'PAID', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='客户充值请求与累计入账事实';

CREATE TABLE IF NOT EXISTS nv_payment_transaction (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '支付交易记录 ID',
    create_time datetime(6) NOT NULL COMMENT '记录创建的 UTC 时间点',
    update_time datetime(6) DEFAULT NULL COMMENT '记录最近更新的 UTC 时间点；尚未更新时可为 NULL',
    type varchar(16) NOT NULL COMMENT '所属业务类型：DEPOSIT 充值、WITHDRAWAL 提现，用于解释 ref_id',
    ref_id bigint NOT NULL COMMENT '所属业务记录主键；DEPOSIT 指 nv_deposit.id，WITHDRAWAL 指 nv_withdrawal.id',
    operation varchar(16) NOT NULL COMMENT 'Provider 操作：COLLECTION 代收、TRANSFER 代付',
    transaction_no varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT '平台不可变支付交易号；同一次执行的重试必须复用',
    status varchar(16) NOT NULL COMMENT '交易状态：IN_PROGRESS 执行中、COMPLETED 已成功、FAILED 本次失败、CLOSED 发起已关闭；不同于业务请求状态',
    amount decimal(19,2) NOT NULL COMMENT '创建时冻结的发起金额，单位 NGN；代收为目标本金、最多两位小数，代付为正整数净额，不随后续实收累计改变',
    initiated_at datetime(6) NOT NULL COMMENT '创建时冻结的发起 UTC 时间点，精确到整秒',
    provider_transaction_no varchar(191) DEFAULT NULL
        COMMENT 'Provider 的父交易编号；尚未取得时为 NULL，首次绑定后不得替换为另一编号',
    checkout_url varchar(2048) DEFAULT NULL COMMENT '代收收银台地址；代付或尚未取得地址时为 NULL',
    collection_redirect_url varchar(2048) DEFAULT NULL
        COMMENT '代收浏览器返回地址快照；代付为 NULL',
    callback_url varchar(2048) NOT NULL COMMENT '创建时冻结的 Provider 后端回调地址',
    payment_channel_id bigint DEFAULT NULL COMMENT '创建交易时选择的支付通道 ID；可为 NULL',
    channel_title varchar(100) NOT NULL COMMENT '创建交易时保存的支付通道标题快照',
    provider varchar(32) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL
        COMMENT 'Provider 快照：nekpay、watchpay、suppay、shpay；允许 NULL',
    provider_channel_code varchar(191) DEFAULT NULL
        COMMENT 'Provider 通道代码快照；SHPay 使用应用 ID 时可为 NULL',
    app_id varchar(191) DEFAULT NULL COMMENT 'Provider 应用 ID 快照，SHPay 使用；其他 Provider 可为 NULL',
    provider_bank_code varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin
        DEFAULT NULL COMMENT '创建代付尝试时冻结的 Provider 银行路由代码；代收为 NULL',
    mch_id varchar(191) DEFAULT NULL COMMENT '创建时冻结的 Provider 商户 ID；可为 NULL',
    endpoint varchar(2048) DEFAULT NULL COMMENT '创建时冻结的发起地址，不用于当前辅助查询；可为 NULL',
    secret varchar(4000) DEFAULT NULL COMMENT '创建时冻结的发起及回调密钥；敏感值，不写入对象字符串或普通日志；可为 NULL',
    completion_source varchar(16) DEFAULT NULL COMMENT '最终支付子交易结果的应用来源：PROVIDER 渠道、ADMIN 人工；未应用最终结果时为 NULL，发起阶段失败也可为空',
    completion_admin_id bigint DEFAULT NULL COMMENT '人工应用最终支付子交易结果的管理员对应的 RBAC 用户主键 az_user.id；非人工应用或尚未应用时为 NULL',
    completion_time datetime(6) DEFAULT NULL COMMENT '首次应用最终支付子交易结果的 UTC 时间点；未应用时为 NULL，发起阶段失败也可为空',
    completion_reason varchar(500) DEFAULT NULL COMMENT '人工应用最终支付子交易结果时记录的原因；Provider 结果、尚未应用或未提供原因时为 NULL',
    error_msg varchar(500) DEFAULT NULL
        COMMENT '当前执行阶段保存的脱敏错误诊断；无错误时可为 NULL',
    request_data mediumtext DEFAULT NULL
        COMMENT '最近发起请求的完整原文，外呼前独立事务保存；未保存时为 NULL，含敏感值',
    response_data mediumtext DEFAULT NULL
        COMMENT '最近发起响应的完整原文，解析验签前独立事务保存；未取得或重试先清空时为 NULL，含敏感值',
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
        provider IS NULL OR provider IN ('nekpay', 'watchpay', 'suppay', 'shpay')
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='一次代收交易或一次代付尝试的执行快照与审计';

CREATE TABLE IF NOT EXISTS nv_payment_sub_transaction (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '支付子交易记录 ID',
    create_time datetime(6) NOT NULL COMMENT '接受并应用该支付结果的 UTC 时间点',
    transaction_no varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT '所属平台支付交易号',
    payment_type varchar(16) DEFAULT NULL COMMENT '代收付款类型：INITIAL 完成父交易、REPEAT 追加入账；代付为 NULL，REPEAT 可先于 INITIAL 投递',
    outcome varchar(16) NOT NULL COMMENT '支付结果：SUCCEEDED 成功、FAILED 失败；代收只记录成功，代付可记录两者',
    payment_no varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin
        DEFAULT NULL COMMENT 'Provider 付款级标识，与父交易号不同；人工确认记录为 NULL',
    amount decimal(19,2) NOT NULL COMMENT '平台入账或代付金额，单位 NGN、两位小数；代收按原始金额逐笔 HALF_UP 后可为零，代付为正整数',
    provider_amount decimal(23,6) NOT NULL COMMENT '原始支付结果金额，单位 NGN、最多六位有效小数且为正；重复及冲突核对使用此值，代付另要求整数',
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
    CONSTRAINT ck_payment_sub_transaction_amount CHECK (
        amount > 0 OR (amount = 0 AND payment_type IS NOT NULL
            AND payment_type IN ('INITIAL', 'REPEAT') AND outcome = 'SUCCEEDED')
    ),
    CONSTRAINT ck_payment_sub_transaction_provider_amount CHECK (provider_amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='交易下已接受的独立支付结果证据';

CREATE TABLE IF NOT EXISTS nv_provider_callback_log (
    id bigint NOT NULL AUTO_INCREMENT COMMENT '本次回调投递的独立日志 ID',
    create_time datetime(6) NOT NULL COMMENT '本次回调处理完成后准备保存日志的 UTC 时间点，不是 HTTP 请求到达时刻',
    payment_transaction_id bigint NOT NULL COMMENT '路由绑定的支付交易记录 ID',
    payment_sub_transaction_id bigint DEFAULT NULL
        COMMENT '本次回调关联的权威支付子交易 ID；未产生或未匹配子交易时为 NULL',
    transaction_no varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT '路由绑定的平台支付交易号',
    payload mediumtext NOT NULL COMMENT '已脱敏的回调报文快照，最多六十四 KiB；不应当用作原始验签输入',
    content_type varchar(191) DEFAULT NULL COMMENT '本次请求的 Content-Type 摘要，缺失时可为 NULL',
    result varchar(32) NOT NULL COMMENT '回调处理分类：APPLIED 已应用、RECORDED 仅记录、DUPLICATE 重复、INVALID 无效、CONFLICT 冲突、PROCESSING_FAILED 处理失败',
    message varchar(500) NOT NULL COMMENT '稳定、脱敏的处理诊断，不等同于 Provider 确认正文',
    http_status int NOT NULL COMMENT '保存日志时计划回复的 ACK HTTP 状态，不保证已写出或 Provider 已收到',
    truncated tinyint(1) NOT NULL DEFAULT '0' COMMENT '脱敏报文是否因大小上限截断：0 否、1 是',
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
  COMMENT='每次 Provider 回调投递的处理与脱敏报文审计';
