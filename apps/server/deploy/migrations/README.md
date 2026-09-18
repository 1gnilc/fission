# Platform amount migration

For databases created before the two-place Platform Amount contract, run `20260911-money-preflight.sql` first. It is read-only and returns each affected table, column, record ID and original value. Any returned record blocks migration; review the related balances, Ledger entries and payment facts together instead of independently rounding them.

For a lossless database, stop all application writers and run `20260911-money-to-cents.sql` once. The script repeats the guard, copies the old Sub-Transaction amount to provider_amount, then narrows the 23 ordinary columns and installs the successful-Collection zero-posting constraint. MySQL DDL implicitly commits, so retain the normal deployment database backup and inspect the last completed statement after a failed DDL execution. A guard rejection leaves the named procedure present; remove it before a reviewed retry.

The scripts do not change the external merchant balance precision or percentage column shapes. New installations use `deploy/sql` directly.

`MoneyMigrationIT` executes these scripts against isolated MySQL. It verifies lossless preservation, rejection before any high-precision history is changed, and the distinction between zero Collection and zero Transfer outcomes.

# Withdrawal operation evidence

Before deploying the Admin and Server changes for ADR-0041 together, run `20260913-withdrawal-operation-evidence.sql`. It permits absent recipient-change reasons and preserves existing recipient-change history. The DDL can be rerun and does not modify Withdrawal rejection or termination reasons.

Retry and manual-confirmation requests now require `expectedTransactionNo`; older clients must be upgraded with the Server. The application does not run this migration automatically.

For environments that applied the earlier acknowledgement-table implementation, deploy the updated Server instances first, then run `20260913-remove-transfer-acknowledgement.sql` so no older instance can still write to the removed table. It drops the unneeded acknowledgement table and its contents; the corrected current schema never creates that table. Manual acknowledgement no longer accepts a reason or persists a separate audit record. It still requires the expected transaction number and retains its state-transition and idempotency checks.

# Admin locale namespaces

When upgrading an existing database to the Admin module-based locale files, run `20260915-admin-locale-namespaces.sql` together with the frontend update. It replaces the stored menu titles `page.dashboard.title` and `page.auth.profile` with `dashboard.title` and `auth.profile`. Only exact old-key matches are changed; custom titles remain intact. The script is safe to repeat and is not run automatically. Fresh databases receive the new keys from `02_admin.sql`.

# Admin Market paths

Run `20260917-admin-market-paths.sql` for existing databases to rename the built-in Market directory and its Product Category and Product routes from `/market-management` to `/market`. Menu identities and role grants stay the same. The script only changes exact old paths, is safe to repeat, and is not run automatically. Fresh databases receive the new paths from `19_market.sql`.

After migration, invalidate the Admin navigation cache keys matching `sys:admin:menu-routes:*` in the application's Redis database, or allow their 30-minute TTL to expire, then reload Admin to fetch the route tree again. Update bookmarks to `/market/category` and `/market/product`; the old paths are no longer registered.

# 中文 COMMENT 迁移

`20260918-chinese-schema-comments.sql` 为已经完成适用历史结构迁移的数据库补齐中文表、列说明，覆盖当前 41 张永久表和 395 个字段。新库按 `deploy/sql` 的顺序初始化即可；应用不会自动执行迁移。

在 Server 目录执行，连接信息替换为目标环境，密码通过客户端交互输入：

```bash
mysql --default-character-set=utf8mb4 -h <host> -u <user> -p <database> \
  < deploy/migrations/20260918-chinese-schema-comments.sql
```

执行账号需要读取目标表元数据，以及 `CREATE ROUTINE`、`ALTER ROUTINE`、`EXECUTE`、`CREATE TEMPORARY TABLES` 和目标表的 `ALTER`、`CREATE`、`INSERT` 权限（[MySQL ALTER TABLE 权限要求](https://dev.mysql.com/doc/refman/8.4/en/alter-table.html)）。使用常规部署备份；在维护窗口暂停应用写入，保持表结构稳定并串行运行迁移。

脚本先检查全部目标表与字段，再执行任何目标表 DDL：表必须存在且使用 InnoDB；列类型及 unsigned、精度、可空性、默认值、自动增长、字符集和显式排序规则必须匹配迁移快照。缺列、目标表中的额外列、生成列、不可见列和额外的 `ON UPDATE` 等属性都会触发 `COMMENT migration blocked`。SQL NULL 与空字符串分别检查。索引与约束由已有结构迁移负责，本次不重建或修复它们。

`sys_i18n` 的建表语句未指定表级 COLLATE，因此允许其未显式指定排序规则的文本列保留实际 utf8mb4 排序规则；`message_key` 仍要求 `utf8mb4_bin`。其他目标列按声明检查。所有列更新都会带回实际字符集和排序规则，不会套用统一排序规则。

通过预检后，脚本只对注释有差异的表执行 DDL，输出 `changed_table_count`；紧接着再次执行应为 `0`。列定义完整保留，业务数据、列顺序、索引和约束保持不变。由 MySQL 选择 DDL 算法；MySQL 8.4 验证中，产品流水等表的这类列重述要求 `COPY`，因此需要预留表重建的耗时与空间，也可能等待其他事务释放元数据锁。注释变更不代表物理执行一定只改元数据。

MySQL DDL 隐式提交，不能依靠事务回滚整批注释。结构预检失败时，报错指出不匹配的表或列，目标表尚未修改；先核对结构并完成缺失的历史升级。DDL 执行中途失败时，前面成功的 COMMENT 已生效，排除故障后可以重跑本脚本以完成剩余修改。脚本会清理临时表，并在重跑时重建自身的迁移过程。

历史迁移保留原样，必须先于本次注释迁移完成。`20260911-money-to-cents.sql` 含省略 COMMENT 的列重述且不是可任意重放的脚本；可重放的 `20260913-withdrawal-operation-evidence.sql` 会恢复旧英文 `reason` 注释。如果部署流程确实需要再次执行该提现迁移，随后重跑本次注释修正。以后发生结构或业务契约变更时追加新迁移，按版本顺序执行。

`DatabaseCommentsMigrationIT` 在 Testcontainers MySQL 中验证新库与升级库的 COMMENT 一致、重复执行、当前初始化重放、原有数据与结构保持，以及预检拒绝不兼容结构。COMMENT 的中文语义由对应业务契约审查，测试中的汉字覆盖检查只检测遗漏。
