-- Baseline: 8201175883576466224f58058a3546ab5d35790c.
-- This changeset is intentionally one-shot and non-idempotent.
-- Market relationships remain indexed and are validated by accepted Market workflows.

DROP TEMPORARY TABLE IF EXISTS market_foreign_key_migration_expected;
CREATE TEMPORARY TABLE market_foreign_key_migration_expected (
    table_name varchar(64) NOT NULL,
    constraint_name varchar(64) NOT NULL,
    PRIMARY KEY (table_name, constraint_name)
);

INSERT INTO market_foreign_key_migration_expected (table_name, constraint_name)
VALUES
    ('nv_product', 'fk_product_category'),
    ('nv_customer_product_order', 'fk_customer_product_order_customer'),
    ('nv_customer_product_order', 'fk_customer_product_order_product'),
    ('nv_customer_product_ledger', 'fk_product_ledger_order'),
    ('nv_customer_product_ledger', 'fk_product_ledger_customer'),
    ('nv_customer_product_ledger', 'fk_product_ledger_product');

DROP TEMPORARY TABLE IF EXISTS market_foreign_key_migration_issue;
CREATE TEMPORARY TABLE market_foreign_key_migration_issue (
    issue_type varchar(64) NOT NULL,
    source_id varchar(191) NOT NULL,
    detail varchar(1000) NOT NULL
);

INSERT INTO market_foreign_key_migration_issue (issue_type, source_id, detail)
SELECT 'FOREIGN_KEY_NOT_FOUND', expected.constraint_name,
       CONCAT('required on ', expected.table_name)
FROM market_foreign_key_migration_expected expected
LEFT JOIN information_schema.referential_constraints actual
  ON actual.constraint_schema = DATABASE()
 AND actual.table_name = expected.table_name
 AND actual.constraint_name = expected.constraint_name
WHERE actual.constraint_name IS NULL;

INSERT INTO market_foreign_key_migration_issue (issue_type, source_id, detail)
SELECT 'UNEXPECTED_FOREIGN_KEY', actual.constraint_name,
       CONCAT('unexpected on ', actual.table_name)
FROM information_schema.referential_constraints actual
LEFT JOIN market_foreign_key_migration_expected expected
  ON expected.table_name = actual.table_name
 AND expected.constraint_name = actual.constraint_name
WHERE actual.constraint_schema = DATABASE()
  AND actual.table_name IN (
      'nv_product',
      'nv_customer_product_order',
      'nv_customer_product_ledger'
  )
  AND expected.constraint_name IS NULL;

INSERT INTO market_foreign_key_migration_issue (issue_type, source_id, detail)
SELECT 'TARGET_INDEX_ALREADY_EXISTS', index_name,
       CONCAT('already exists on ', table_name)
FROM information_schema.statistics
WHERE table_schema = DATABASE()
  AND (table_name, index_name) IN (
      ('nv_customer_product_order', 'idx_customer_product_order_product'),
      ('nv_customer_product_ledger', 'idx_product_ledger_product')
  );

SELECT issue_type, source_id, detail
FROM market_foreign_key_migration_issue
ORDER BY issue_type, source_id;

DROP TEMPORARY TABLE IF EXISTS market_foreign_key_migration_gate;
CREATE TEMPORARY TABLE market_foreign_key_migration_gate (
    issue_count bigint NOT NULL,
    CONSTRAINT ck_market_foreign_key_migration_gate CHECK (issue_count = 0)
);

INSERT INTO market_foreign_key_migration_gate (issue_count)
SELECT COUNT(*) FROM market_foreign_key_migration_issue;

DROP TEMPORARY TABLE market_foreign_key_migration_gate;
DROP TEMPORARY TABLE market_foreign_key_migration_issue;
DROP TEMPORARY TABLE market_foreign_key_migration_expected;

ALTER TABLE nv_customer_product_ledger
    DROP FOREIGN KEY fk_product_ledger_order,
    DROP FOREIGN KEY fk_product_ledger_customer,
    DROP FOREIGN KEY fk_product_ledger_product,
    ADD KEY idx_product_ledger_product (product_id);

ALTER TABLE nv_customer_product_order
    DROP FOREIGN KEY fk_customer_product_order_customer,
    DROP FOREIGN KEY fk_customer_product_order_product,
    ADD KEY idx_customer_product_order_product (product_id);

ALTER TABLE nv_product
    DROP FOREIGN KEY fk_product_category;
