-- qint_0826 one-off cleanup for the unmapped historical Withdrawal.
-- Remove its Provider execution records first so the Payment Bank migration
-- does not replace WITHDRAWAL_BANK_NOT_FOUND with TRANSFER_WITHDRAWAL_NOT_FOUND.
START TRANSACTION;

DELETE callback_log
FROM nv_provider_callback_log callback_log
JOIN nv_payment_transaction transaction_record
  ON transaction_record.id = callback_log.payment_transaction_id
WHERE transaction_record.type = 'WITHDRAWAL'
  AND transaction_record.ref_id = 1
  AND transaction_record.transaction_no = 'PT20000101000000000000001';

DELETE FROM nv_withdrawal_recipient_change_log
WHERE withdrawal_id = 1;

DELETE FROM nv_payment_transaction
WHERE id = 15
  AND type = 'WITHDRAWAL'
  AND ref_id = 1
  AND transaction_no = 'PT20000101000000000000001';

DELETE FROM nv_withdrawal
WHERE id = 1
  AND customer_id = 2
  AND bank_name = '5TT MFB'
  AND bank_code = '090832';

COMMIT;
