-- Read-only: every returned record blocks lossless migration.
SELECT 'nv_customer' AS table_name, 'balance' AS column_name, id, CAST(balance AS CHAR) AS value FROM nv_customer WHERE balance <> TRUNCATE(balance, 2) OR ABS(balance) > 99999999999999999.99
UNION ALL
SELECT 'nv_customer' AS table_name, 'deposit_total' AS column_name, id, CAST(deposit_total AS CHAR) AS value FROM nv_customer WHERE deposit_total <> TRUNCATE(deposit_total, 2) OR ABS(deposit_total) > 99999999999999999.99
UNION ALL
SELECT 'nv_customer' AS table_name, 'withdraw_total' AS column_name, id, CAST(withdraw_total AS CHAR) AS value FROM nv_customer WHERE withdraw_total <> TRUNCATE(withdraw_total, 2) OR ABS(withdraw_total) > 99999999999999999.99
UNION ALL
SELECT 'nv_customer_ledger' AS table_name, 'amount' AS column_name, id, CAST(amount AS CHAR) AS value FROM nv_customer_ledger WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99
UNION ALL
SELECT 'nv_customer_ledger' AS table_name, 'balance_before' AS column_name, id, CAST(balance_before AS CHAR) AS value FROM nv_customer_ledger WHERE balance_before <> TRUNCATE(balance_before, 2) OR ABS(balance_before) > 99999999999999999.99
UNION ALL
SELECT 'nv_customer_ledger' AS table_name, 'balance_after' AS column_name, id, CAST(balance_after AS CHAR) AS value FROM nv_customer_ledger WHERE balance_after <> TRUNCATE(balance_after, 2) OR ABS(balance_after) > 99999999999999999.99
UNION ALL
SELECT 'nv_deposit_amount_option' AS table_name, 'amount' AS column_name, id, CAST(amount AS CHAR) AS value FROM nv_deposit_amount_option WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99
UNION ALL
SELECT 'nv_deposit_amount_option' AS table_name, 'gift' AS column_name, id, CAST(gift AS CHAR) AS value FROM nv_deposit_amount_option WHERE gift <> TRUNCATE(gift, 2) OR ABS(gift) > 99999999999999999.99
UNION ALL
SELECT 'nv_deposit' AS table_name, 'principal' AS column_name, id, CAST(principal AS CHAR) AS value FROM nv_deposit WHERE principal <> TRUNCATE(principal, 2) OR ABS(principal) > 99999999999999999.99
UNION ALL
SELECT 'nv_deposit' AS table_name, 'gift' AS column_name, id, CAST(gift AS CHAR) AS value FROM nv_deposit WHERE gift <> TRUNCATE(gift, 2) OR ABS(gift) > 99999999999999999.99
UNION ALL
SELECT 'nv_deposit' AS table_name, 'paid_amount' AS column_name, id, CAST(paid_amount AS CHAR) AS value FROM nv_deposit WHERE paid_amount <> TRUNCATE(paid_amount, 2) OR ABS(paid_amount) > 99999999999999999.99
UNION ALL
SELECT 'nv_payment_transaction' AS table_name, 'amount' AS column_name, id, CAST(amount AS CHAR) AS value FROM nv_payment_transaction WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99
UNION ALL
SELECT 'nv_payment_sub_transaction' AS table_name, 'amount' AS column_name, id, CAST(amount AS CHAR) AS value FROM nv_payment_sub_transaction WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99
UNION ALL
SELECT 'nv_withdrawal_amount_option' AS table_name, 'amount' AS column_name, id, CAST(amount AS CHAR) AS value FROM nv_withdrawal_amount_option WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99
UNION ALL
SELECT 'nv_withdrawal' AS table_name, 'amount' AS column_name, id, CAST(amount AS CHAR) AS value FROM nv_withdrawal WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99
UNION ALL
SELECT 'nv_withdrawal' AS table_name, 'fee' AS column_name, id, CAST(fee AS CHAR) AS value FROM nv_withdrawal WHERE fee <> TRUNCATE(fee, 2) OR ABS(fee) > 99999999999999999.99
UNION ALL
SELECT 'nv_withdrawal' AS table_name, 'net_amount' AS column_name, id, CAST(net_amount AS CHAR) AS value FROM nv_withdrawal WHERE net_amount <> TRUNCATE(net_amount, 2) OR ABS(net_amount) > 99999999999999999.99
UNION ALL
SELECT 'nv_product' AS table_name, 'amount' AS column_name, id, CAST(amount AS CHAR) AS value FROM nv_product WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99
UNION ALL
SELECT 'nv_customer_product_order' AS table_name, 'amount' AS column_name, id, CAST(amount AS CHAR) AS value FROM nv_customer_product_order WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99
UNION ALL
SELECT 'nv_customer_product_order' AS table_name, 'earned_amount' AS column_name, id, CAST(earned_amount AS CHAR) AS value FROM nv_customer_product_order WHERE earned_amount <> TRUNCATE(earned_amount, 2) OR ABS(earned_amount) > 99999999999999999.99
UNION ALL
SELECT 'nv_customer_product_order' AS table_name, 'earning_balance' AS column_name, id, CAST(earning_balance AS CHAR) AS value FROM nv_customer_product_order WHERE earning_balance <> TRUNCATE(earning_balance, 2) OR ABS(earning_balance) > 99999999999999999.99
UNION ALL
SELECT 'nv_customer_product_order' AS table_name, 'last_earning' AS column_name, id, CAST(last_earning AS CHAR) AS value FROM nv_customer_product_order WHERE last_earning <> TRUNCATE(last_earning, 2) OR ABS(last_earning) > 99999999999999999.99
UNION ALL
SELECT 'nv_customer_product_ledger' AS table_name, 'amount' AS column_name, id, CAST(amount AS CHAR) AS value FROM nv_customer_product_ledger WHERE amount <> TRUNCATE(amount, 2) OR ABS(amount) > 99999999999999999.99;
