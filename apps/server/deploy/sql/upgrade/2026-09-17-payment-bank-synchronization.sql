-- Run once on an existing deployment before starting the updated Server.
-- Existing channels have no synchronization source until explicitly configured.
ALTER TABLE nv_payment_channel
    ADD COLUMN bank_list_query_endpoint varchar(512) CHARACTER SET utf8mb4
        COLLATE utf8mb4_bin DEFAULT NULL COMMENT 'Bank List Query Endpoint',
    ADD COLUMN bank_list_query_secret varchar(512) DEFAULT NULL COMMENT 'Bank List Query Secret',
    ADD CONSTRAINT ck_payment_channel_bank_list_query CHECK (
        (bank_list_query_endpoint IS NULL AND bank_list_query_secret IS NULL)
        OR (bank_list_query_endpoint IS NOT NULL AND bank_list_query_secret IS NOT NULL)
    );
