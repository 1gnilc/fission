-- Only for databases that already have VIP levels without bonus fields.
SET NAMES utf8mb4;

CREATE TEMPORARY TABLE vip_bonus_upgrade_gate (
    valid tinyint NOT NULL,
    CONSTRAINT ck_vip_bonus_upgrade_baseline CHECK (valid = 1)
);
INSERT INTO vip_bonus_upgrade_gate (valid)
SELECT COUNT(*) = 2
   AND NOT EXISTS (
       SELECT 1 FROM information_schema.columns
       WHERE table_schema = DATABASE()
         AND ((table_name = 'nv_vip_level_rule' AND column_name = 'vip_bonus_rate')
           OR (table_name = 'nv_customer_product_ledger' AND column_name = 'vip_bonus_amount'))
   )
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND ((table_name = 'nv_vip_level_rule' AND column_name = 'experience_threshold')
    OR (table_name = 'nv_customer_product_ledger' AND column_name = 'amount'));
DROP TEMPORARY TABLE vip_bonus_upgrade_gate;

ALTER TABLE nv_vip_level_rule
    ADD COLUMN vip_bonus_rate decimal(5,2) NOT NULL DEFAULT 0.00 AFTER experience_threshold,
    ADD CONSTRAINT ck_vip_level_rule_bonus CHECK (vip_bonus_rate BETWEEN 0.00 AND 100.00);

ALTER TABLE nv_customer_product_ledger
    ADD COLUMN vip_bonus_amount decimal(23,6) NOT NULL DEFAULT 0.000000 AFTER amount,
    ADD CONSTRAINT ck_product_ledger_vip_bonus CHECK (
        vip_bonus_amount BETWEEN 0 AND amount AND (type = 1 OR vip_bonus_amount = 0)
    );
