-- Run after the Provider-owned endpoint and DxPay upgrades, with application writes stopped.
-- Copies the old configuration code to both operation codes. Historical transactions are untouched.
-- MySQL DDL commits implicitly. Do not use mysql --force.
SET NAMES utf8mb4;
DROP PROCEDURE IF EXISTS split_payment_channel_codes;
DELIMITER $$
CREATE PROCEDURE split_payment_channel_codes()
BEGIN
    DECLARE old_columns INT DEFAULT 0;
    DECLARE new_columns INT DEFAULT 0;
    SELECT COUNT(*) INTO old_columns FROM information_schema.columns
      WHERE table_schema = DATABASE() AND table_name = 'nv_payment_channel'
        AND column_name = 'provider_channel_code';
    SELECT COUNT(*) INTO new_columns FROM information_schema.columns
      WHERE table_schema = DATABASE() AND table_name = 'nv_payment_channel'
        AND column_name IN ('collection_channel_code', 'transfer_channel_code');
    IF old_columns = 1 AND new_columns = 0 THEN
        ALTER TABLE nv_payment_channel
            ADD COLUMN collection_channel_code varchar(191) CHARACTER SET utf8mb4
                COLLATE utf8mb4_bin DEFAULT NULL COMMENT 'Collection Channel Code' AFTER provider_channel_code,
            ADD COLUMN transfer_channel_code varchar(191) CHARACTER SET utf8mb4
                COLLATE utf8mb4_bin DEFAULT NULL COMMENT 'Transfer Channel Code' AFTER collection_channel_code;
        UPDATE nv_payment_channel SET collection_channel_code = provider_channel_code,
            transfer_channel_code = provider_channel_code;
        ALTER TABLE nv_payment_channel
            DROP CHECK ck_payment_channel_provider_configuration,
            DROP INDEX uk_payment_channel_provider_code,
            DROP COLUMN provider_channel_code,
            ADD UNIQUE KEY uk_payment_channel_provider_codes
                (provider, collection_channel_code, transfer_channel_code),
            ADD CONSTRAINT ck_payment_channel_provider_configuration CHECK (
                (provider IN ('shpay', 'xingqiupay') AND collection_channel_code IS NULL
                    AND transfer_channel_code IS NULL AND app_id IS NOT NULL)
                OR (provider NOT IN ('shpay', 'xingqiupay') AND collection_channel_code IS NOT NULL
                    AND transfer_channel_code IS NOT NULL AND app_id IS NULL)
            );
    ELSEIF NOT (old_columns = 0 AND new_columns = 2) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Unexpected payment channel code schema; inspect migration state';
    END IF;
END$$
DELIMITER ;
CALL split_payment_channel_codes();
DROP PROCEDURE split_payment_channel_codes;
