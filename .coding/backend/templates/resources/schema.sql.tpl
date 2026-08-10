CREATE TABLE IF NOT EXISTS {{tableName}} (
    {{idColumn}} BIGINT NOT NULL AUTO_INCREMENT COMMENT 'Stable primary key',
    deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'Logical deletion flag',
    version INT NOT NULL DEFAULT 0 COMMENT 'Optimistic locking version',
    create_time DATETIME(6) NOT NULL COMMENT 'Creation instant in UTC',
    update_time DATETIME(6) NOT NULL COMMENT 'Last modification instant in UTC',
    code VARCHAR(160) NOT NULL COMMENT 'Unique business code',
    name VARCHAR(320) NOT NULL COMMENT 'Display name',
    PRIMARY KEY ({{idColumn}}),
    UNIQUE KEY uk_{{tableName}}_code (code)
) COMMENT='{{resourceDisplayName}} records';
