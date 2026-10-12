-- Position the existing wallet directory immediately after Finance.
UPDATE az_menu wallet JOIN az_menu finance ON finance.name = 'Finance' AND finance.del = 0
SET wallet.`order` = finance.`order` + 1
WHERE wallet.name = 'ComputeWallet' AND wallet.del = 0;
