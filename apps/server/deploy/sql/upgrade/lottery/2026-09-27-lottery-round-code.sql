-- Apply once to an existing Lottery schema before deploying the matching applications.
-- Existing round IDs become their initial display codes; related records keep the same round_id.
SET NAMES utf8mb4;

ALTER TABLE nv_lottery_round
    CHANGE COLUMN name code varchar(100) NOT NULL;
UPDATE nv_lottery_round SET code = CAST(id AS CHAR);
ALTER TABLE nv_lottery_round
    ADD UNIQUE KEY uk_lottery_round_code (code);
