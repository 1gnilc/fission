-- Run before deploying the matching Server and Admin together.
ALTER TABLE nv_withdrawal_recipient_change_log
    MODIFY COLUMN reason varchar(500) DEFAULT NULL COMMENT 'Optional recipient change reason';
