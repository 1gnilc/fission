-- Preserve the current single rate; completed earning records and Setting Logs remain immutable.
SET NAMES utf8mb4;
START TRANSACTION;
INSERT INTO nv_setting (name, value)
SELECT 'COMPUTE_WALLET_EARNING_TIERS',
       CONCAT('[{"minimumBalance":"0.00","dailyEarningRate":"', value, '"}]')
FROM nv_setting WHERE name = 'COMPUTE_WALLET_EARNING_RATE'
ON DUPLICATE KEY UPDATE name = VALUES(name);
INSERT INTO nv_setting (name, value) VALUES ('COMPUTE_WALLET_EARNING_TIERS', '[]')
ON DUPLICATE KEY UPDATE name = VALUES(name);
DELETE FROM nv_setting WHERE name = 'COMPUTE_WALLET_EARNING_RATE';
COMMIT;
