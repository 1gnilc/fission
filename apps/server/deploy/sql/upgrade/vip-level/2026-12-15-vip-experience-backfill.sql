-- Pause purchase writes before running this script in a dedicated mysql session.
SET NAMES utf8mb4;

CREATE TEMPORARY TABLE vip_experience_backfill_gate (
    valid tinyint NOT NULL,
    CONSTRAINT ck_vip_experience_backfill_rules CHECK (valid = 1)
);

START TRANSACTION;

-- Keep threshold validation and promotion on the same configuration.
SELECT vip_level FROM nv_vip_level_rule ORDER BY vip_level FOR UPDATE;

INSERT INTO vip_experience_backfill_gate (valid)
SELECT COUNT(*) = 10 AND COUNT(CASE
           WHEN vip_level BETWEEN 1 AND 10 AND experience_threshold > 0
            AND (previous_threshold IS NULL OR experience_threshold > previous_threshold)
           THEN 1
       END) = 10
FROM (
    SELECT vip_level, experience_threshold,
           LAG(experience_threshold) OVER (ORDER BY vip_level) AS previous_threshold
    FROM nv_vip_level_rule
) rules;

UPDATE nv_customer customer
JOIN vip_experience_backfill_gate gate ON gate.valid = 1
LEFT JOIN (
    SELECT customer_id, ROUND(SUM(amount), 2) AS total_experience
    FROM nv_customer_product_order
    WHERE del = 0
    GROUP BY customer_id
) orders ON orders.customer_id = customer.id
SET customer.vip_level = GREATEST(customer.vip_level, COALESCE((
        SELECT MAX(rule.vip_level)
        FROM nv_vip_level_rule rule
        WHERE rule.experience_threshold <= GREATEST(customer.vip_experience, COALESCE(orders.total_experience, 0))
    ), 0)),
    customer.vip_experience = GREATEST(customer.vip_experience, COALESCE(orders.total_experience, 0))
WHERE customer.del = 0;

COMMIT;

DROP TEMPORARY TABLE vip_experience_backfill_gate;
