-- One-time upgrade of the pre-Compute-Wallet Customer schema.
ALTER TABLE nv_customer
    ADD COLUMN compute_wallet_balance decimal(23,6) NOT NULL DEFAULT '0.000000' COMMENT '算力钱包余额' AFTER balance,
    ADD COLUMN compute_earning_total decimal(23,6) NOT NULL DEFAULT '0.000000' COMMENT '累计算力收益金额' AFTER compute_wallet_balance;
