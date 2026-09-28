-- Apply once before deploying the matching applications, with application writes stopped.
-- Keep issued numbers and all internal IDs, winner links and ledger references unchanged.
ALTER TABLE nv_lottery_number
    ADD COLUMN number varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs DEFAULT NULL AFTER round_id;
UPDATE nv_lottery_number SET number = CAST(id AS CHAR);
ALTER TABLE nv_lottery_number
    MODIFY COLUMN number varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs NOT NULL,
    ADD UNIQUE KEY uk_lottery_number_round_number (round_id, number);
