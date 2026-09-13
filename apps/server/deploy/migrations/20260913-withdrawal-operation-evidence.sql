-- Run before deploying the matching Server and Admin together.
ALTER TABLE nv_withdrawal_recipient_change_log
    MODIFY COLUMN reason varchar(500) DEFAULT NULL COMMENT 'Optional recipient change reason';

CREATE TABLE IF NOT EXISTS nv_withdrawal_transfer_acknowledgement (
    transaction_no varchar(64) NOT NULL COMMENT 'Expected Transfer Attempt',
    withdrawal_id bigint NOT NULL,
    admin_id bigint NOT NULL,
    acknowledged_at datetime(6) NOT NULL,
    reason varchar(500) DEFAULT NULL COMMENT 'Optional manual acknowledgement evidence',
    PRIMARY KEY (transaction_no),
    KEY idx_transfer_acknowledgement_withdrawal (withdrawal_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='First manual acknowledgement of a Transfer Attempt';
