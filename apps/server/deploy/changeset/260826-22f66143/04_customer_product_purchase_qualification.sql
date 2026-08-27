-- Requires 01 through 03 in this directory. The changeset is based on
-- 22f661437d0bfe82dd09e53f1af31bc388dc9730 and is intentionally one-shot.

SET NAMES utf8mb4;

ALTER TABLE nv_customer
    ADD COLUMN ever_purchased_product tinyint(1) NOT NULL DEFAULT 0
        COMMENT '是否曾经成功购买过 Earning Product'
        AFTER ever_deposited;

-- A Customer Earning Product Order is durable evidence of a successful
-- Purchase. Order expiry does not remove Withdrawal eligibility.
UPDATE nv_customer customer_record
SET ever_purchased_product = 1
WHERE EXISTS (
    SELECT 1
    FROM nv_customer_product_order product_order
    WHERE product_order.customer_id = customer_record.id
);
