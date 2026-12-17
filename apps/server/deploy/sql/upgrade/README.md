# 数据库升级

本目录用于已存在的数据库。先确认表结构与数据基线，再选择对应路径；日期表示脚本产生时间，不代表可以按文件名把所有 SQL 顺序执行。新建空库使用 [初始化说明](../README.md)。

## 目录

| 目录 | 内容 | 选择依据 |
| --- | --- | --- |
| [baselines/](baselines/) | 已核对生产副本的专用升级与核对记录 | `qint_0909_1`、`qint_0912`、`qint_0917`、`qint_0922`、`qint_0928`、[`qint_1215`](#qint_1215-升级)、[`qint_1216`](#qint_1216-升级) 的实际结构 |
| [payment/](payment/) | 支付 Provider、查询地址、通道编码和银行同步增量 | 已完成的支付结构升级步骤 |
| [compute-wallet/](compute-wallet/README.md) | 算力钱包首次安装 | 当前库尚无算力钱包字段和记录表 |
| [lottery/](lottery/README.md) | 抽奖首次安装及旧抽奖表升级 | 是否已安装抽奖、期次是否仍用 `name`、号码是否已有 `number` 列 |
| [vip-level/](#vip-等级与收益产品) | VIP 等级与收益产品升级、历史经验补计 | 尚未安装 VIP 等级，或已安装但尚无收益加成字段 |
| [现金奖励活动](#现金奖励活动) | 参与、发奖和活动管理 | 已完成 VIP 等级及收益加成升级 |

从 `qint_0928` 基线升级到 2026-09-28 发布版本时，参照 [核对记录与四文件执行顺序](baselines/2026-09-28-qint-0928-baseline.md)。该版本交付包中的 `upgrade-sql/upgrade.sql` 已合并所需步骤，执行后不要再运行各个源脚本。

结构和权限升级均先停止应用写入并备份，使用 mysql 客户端选择目标库，不加 `--force`。MySQL DDL 会隐式提交；中途失败时停止核对，不靠整体事务回滚或跳过错误重跑。下文的历史验证数据仅属于对应副本，不作为其他数据库的版本证明。

## qint_1216 升级

适用于仍使用产品和产品流水 `level`、旧团队查询及工作接口权限的库。升级前有 33 个有效内置角色，尚未安装团队成员菜单、VIP 等级和现金奖励。脚本根据结构和权限检查基线，不限制数据库名称。

1. 停写、备份后，在独立的 mysql 会话中选定目标库，一次执行 [qint_1216 增量升级](baselines/2026-12-17-qint-1216-upgrade.sql)。该脚本已包含团队成员、产品排序和限购、VIP 等级与加成、现金奖励及对应权限。不要再执行 qint_1215、单项结构升级、`20_cash_bonus.sql` 或全量角色目录。重复执行会被前置检查拒绝。
2. 核对末尾订单和流水汇总、空的 VIP 规则表及关闭的活动开关。使用独立 Redis 或清理目标环境的 `sys:admin:menu-access-codes:*` 和 `sys:admin:menu-routes:*` 缓存，再启动匹配版本。保留原用户角色分配。
3. 由具备客户运营设置管理权限的管理员在「系统管理 → VIP 等级设置」保存全部十档累计经验门槛和收益加成比例。门槛须为正且严格递增，加成比例在 0% 至 100% 之间且逐级不降低，可全为零。
4. 保持购买暂停，按下文「VIP 等级与收益产品」第 3、4 步执行并复核[历史经验补计](vip-level/2026-12-15-vip-experience-backfill.sql)。补计不会补发历史加成。由有权管理员另行授予所需运营人员 `cash-bonus:manage`，核对活动设置和奖励支出预估后再决定是否开启。

本地 MySQL 8.0.37 副本已通过备份恢复、升级及重复执行拒绝验证。升级后字段与当前初始化一致，保留原有两个产品关联索引。34 个内置角色、239 项接口授权和 182 项菜单授权与角色目录一致。

## qint_1215 升级

适用于已安装算力钱包和抽奖、仍有旧团队查询权限 `GET:/customer/team-info/{id}`、产品和流水仍有 `level`、尚无 VIP 规则表的数据库。已使用本地 `qint_1215` 的 MySQL 8.0.37 备份恢复并验证。

1. 停写并备份后，选定目标库，使用 mysql 客户端一次执行 [qint_1215 增量升级](baselines/2026-12-16-qint-1215-upgrade.sql)。脚本包含团队成员菜单与授权、产品排序和限购、工作接口权限、VIP 等级及收益加成。不要再执行单独的团队成员、VIP 结构或收益加成脚本。
2. 核对脚本末尾的订单、流水及金额汇总。部署配套版本，使用独立 Redis 或清除目标环境的 `sys:admin:menu-access-codes:*` 和 `sys:admin:menu-routes:*` 菜单缓存。管理员在「系统管理 → VIP 等级设置」保存十档累计经验门槛和加成比例。门槛须为正且严格递增，加成比例可全部为零，须逐级不降低。
3. 按下节第 3、4 步暂停购买并执行 [历史经验补计](vip-level/2026-12-15-vip-experience-backfill.sql)。只补计购买经验与等级，历史收益保持原值。

## VIP 等级与收益产品

按目标库结构选择一条路径。停写、备份并检查字段后再执行，两个升级脚本不可串联。

- **已安装上一版 VIP 等级**。若已有 `nv_vip_level_rule`，且规则表没有 `vip_bonus_rate`、产品流水表没有 `vip_bonus_amount`，只执行 [VIP 收益加成增量升级](vip-level/2026-12-16-vip-bonus.sql)。既有规则和历史流水的加成值均初始化为零。部署匹配的 Server、Admin 和 Mobile，再在「VIP 等级设置」中配置加成。无需重新补计已处理的经验。
- **已有两个加成字段**。跳过结构升级。若仅有一个字段，先核查上次升级结果。
- **尚未安装 VIP 等级**。执行下列步骤。结构升级已包含加成字段，历史收益不补发。

1. 核对目标库已使用当前内置角色目录，`nv_product` 和 `nv_customer_product_ledger` 仍有 `level`，工作权限仍为 `POST:/market/order/complete-work`。停写并备份后，执行 [结构与权限升级](vip-level/2026-12-15-vip-levels.sql) 一次。

   ```bash
   mysql --host=<host> --user=<user> --password --database=<database> \
     < deploy/sql/upgrade/vip-level/2026-12-15-vip-levels.sql
   ```

   脚本保留订单、流水、产品展示顺序和原工作权限 ID，将该权限转到 `POST:/market/product/complete-work`。每个产品的限购数量初始为 1。已有客户运营设置管理角色的用户获得 VIP 等级设置菜单和读写权限，`customer` 角色获得个人进度查询权限。

2. 清除部署环境 Redis 的 `sys:admin:menu-access-codes:*` 和 `sys:admin:menu-routes:*`，部署匹配的 Server、Admin 和 Mobile。由有权管理员保存全部十档正数、严格递增的累计经验门槛及非递减的 VIP 收益加成比例（默认 0.00%）。新版本购买成功时开始累计 VIP 经验。

3. 准备补计时暂停购买写入，等待正在处理的购买事务结束，再在独立 mysql 会话中执行 [历史经验补计](vip-level/2026-12-15-vip-experience-backfill.sql)。十档配置无效时，脚本以 `ck_vip_experience_backfill_rules` 约束错误退出。

   ```bash
   mysql --host=<host> --user=<user> --password --database=<database> \
     < deploy/sql/upgrade/vip-level/2026-12-15-vip-experience-backfill.sql
   ```

4. 在恢复购买前核对累计经验及等级。上线前购买 10,000、上线后购买 3,000 的客户，补计后累计经验为 13,000。保持购买暂停并复跑补计，核对结果一致后恢复购买。

## 现金奖励活动

适用于已完成 VIP 等级及收益加成升级、并采用当前模块级角色目录的数据库。先备份并停止应用写入。从 `apps/server` 依次执行活动资源脚本和最终角色目录。

```bash
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/20_cash_bonus.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/21_admin_capability_roles.sql
```

首次执行后检查 `nv_cash_bonus_participation` 和 `nv_cash_bonus_reward` 已建立、`CASH_BONUS_ENABLED` 为 `false`、`cash-bonus:manage` 已创建。重复执行会保留活动设置及记录。已有管理员的角色绑定沿用原值，由拥有 RBAC 管理能力的管理员向活动运营人员授予 `cash-bonus:manage`。

在启动匹配版本的 Server 前清理部署环境 Redis 的 `sys:admin:menu-access-codes:*` 和 `sys:admin:menu-routes:*`。部署匹配版本的 Admin 与 Mobile。获得角色的运营人员可在「现金奖励 → 活动设置」中开启活动。客户主动加入后，历史购买和邀请计入当前资格。

## Customer 全部下级成员页面

已有当前 Customer 角色目录的数据库，在部署对应 Server/Admin 前执行 [`2026-10-18-customer-descendants.sql`](customer/2026-10-18-customer-descendants.sql)。脚本新增隐藏的团队成员页面，将导航授予四个内置 Customer 管理角色，并复制给已经持有 CustomerList 的 Custom Roles。它同时软删除已退役的客户团队信息 API 权限及其活动角色授权，仅匹配 `GET:/customer/team-info/{id}`，不改变其他 API 权限或用户角色分配。可重复执行；重复初始化不维护 Custom Role 授权。执行前停止写入并备份，执行后清除 `sys:admin:menu-routes:*` 再启动应用。新建空库使用当前初始化脚本。

## qint_0928 升级到 4483672c

2026-09-28 核对的生产副本 `qint_0928` 与 `8304e724` / `8e56b0ba` 的数据库结构相容，不能通过数据库唯一确认应用构建 SHA。按 [qint_0928 核对与升级记录](baselines/2026-09-28-qint-0928-baseline.md) 中的四文件顺序升级；发布包已合并为一个 `upgrade-sql/upgrade.sql`。此路径包含支付结构、银行手动同步、抽奖初始化及内置角色目录，不与下文其他历史迁移重复执行。源副本保持原样，实际合并 SQL 已在隔离 MySQL 8.0.37 中通过结构、数据保留及重复执行拒绝验证。

## qint_0922 升级到 e78775d8

2026-09-22 只读核对的生产副本 `qint_0922` 已完成 KakaPay、提现联系方式和银行同步升级。此次只执行 [`2026-09-22-qint-0922-to-e78775d8.sql`](baselines/2026-09-22-qint-0922-to-e78775d8.sql)，升级到 `main` 的 `e78775d8f59ef09cca49999aa7060a5825517fe4`：

```bash
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/upgrade/baselines/2026-09-22-qint-0922-to-e78775d8.sql
```

执行前停止应用写入并备份，使用 mysql 客户端且不加 `--force`。脚本仅扩展 XingQiuPay 约束并删除支付通道的六项地址配置，保留全部记录、独立密钥和交易地址快照。它替代此基线上的两份 `2026-09-18` 升级；不要重复执行这些旧脚本，也不要重跑 KakaPay 手机号修复、银行同步初始化或空库初始化。DDL 隐式提交，失败后应停止并检查，不能依靠事务整体回滚。完成 SQL 后部署匹配的新代码，旧代码不能继续使用已删除的地址字段。

数据库只能证明它与 `8304e724` / `8e56b0ba` 的数据库版本相容，不能唯一还原应用交付 SHA。版本证据、升级范围和隔离验证结果见 [qint_0922 核对记录](baselines/2026-09-22-qint-0922-baseline.md)。

## 支付银行手动同步权限

部署手动同步入口前，执行 [`2026-09-22-payment-bank-synchronize-action.sql`](payment/2026-09-22-payment-bank-synchronize-action.sql)。若从 `qint_0922` 升级，先完成上述到 `e78775d8` 的结构升级，再执行本脚本。先备份并停止应用写入，使用 mysql 客户端且不加 `--force`。本脚本可重复执行，仅新增同步接口、按钮、文案及 `finance:payment-bank:manage` 角色的两项授权，不修改用户角色或支付数据。完成后清除部署 Redis 中的 `sys:admin:menu-access-codes:*` 和 `sys:admin:menu-routes:*` 缓存再启动应用。

“同步银行”按钮位于导入左侧，确认后同步执行。结果显示成功/失败的 Provider 数量，无可用同步来源时给出提示。复用定时任务的通道选择、锁、原子覆盖与失败后继续处理其他 Provider 的规则；不增加新的角色，不向 Admin 基线或只读依赖角色授权。

## DxPay 增量升级

完成 XingQiuPay 与 Provider 固定地址升级后，执行 [`2026-09-23-add-dxpay.sql`](payment/2026-09-23-add-dxpay.sql)。从 `qint_0922` 原始副本开始时，先完成上文到 `e78775d8` 的升级。本脚本仅扩展三张表的 Provider 约束，允许 `dxpay`，不新增业务字段、不写入商户或密钥、不修改银行数据和角色授权；可重复执行。银行 Excel 及后台配置见 [DxPay 接入说明](../../../../../docs/channel/dxpay/README.md)。

## 收款与转账通道编码拆分

完成上述 DxPay 升级后，停止应用写入并执行 [`2026-09-24-split-payment-channel-codes.sql`](payment/2026-09-24-split-payment-channel-codes.sql)，再部署对应版本并启动应用。新建数据库直接使用当前初始化脚本，无需执行历史升级。不要在本次升级后重新执行旧的 XingQiuPay 配置约束迁移。

脚本将支付通道的旧编码原样复制到 `collection_channel_code` 和 `transfer_channel_code`，删除配置表中的旧列，保留 App ID 类型通道的空值及全部历史交易快照。完成后可分别修改两个编码，组合须在同一 Provider 内唯一。脚本可重复执行且不会重置后续修改；DDL 隐式提交，使用 mysql 客户端时不要加 `--force`。此次未向开发或生产数据库执行该脚本。

已在隔离 MySQL 中验证七个 Provider 的旧编码复制、空值及原有字段保留、历史交易快照不变、重复执行不覆盖修改，以及双编码组合唯一性。标准 `pnpm test`、完整 `pnpm verify:server`、Admin 测试、类型检查、生产构建、格式与 lint 均通过；此次未运行全栈浏览器测试。

## Allpay 增量升级

完成收款与转账通道编码拆分后，停止应用写入并执行 [`2026-10-04-add-allpay.sql`](payment/2026-10-04-add-allpay.sql)，再部署对应应用版本。脚本允许 `allpay` 的商户唯一配置，扩展交易快照与银行映射约束，并增加 Allpay 商户唯一索引。可重复执行，保留现有通道、密钥、交易和银行数据；不创建商户配置或修改权限。新建空库直接使用当前初始化脚本。

使用 mysql 客户端时不要加 `--force`，DDL 会隐式提交。Allpay 配置和银行 Excel 见 [接入说明](../../../../../docs/channel/allpay/README.md)。完成升级后不要重跑更早的 Provider 约束迁移，以免移除 Allpay 支持。

## qint_0917 历史升级路径

历史生产基线 `qint_0917` 是生产环境的 1:1 副本，2026-09-17 核对，MySQL 8.0.37。从该基线开始的 KakaPay 与提现联系方式升级执行：

```bash
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/upgrade/baselines/2026-09-17-qint-0917-to-kakapay.sql
```

执行前停止应用写入并备份，使用 mysql 客户端执行，不加 `--force`。脚本没有 `USE`，由客户端选择目标库。它是一次性升级，先检查旧结构；已升级或不符合前置条件时，在持久修改前中止。MySQL DDL 隐式提交，执行中失败不能依靠事务回滚整个升级，需保留备份和错误输出再处理。

升级新增提现账户、提现快照、收款资料修改日志共 8 个联系方式字段，并扩展 3 个 Provider 约束允许 `kakapay`。只回填 Customer 区号严格为 `234`、本地号码为 10 位 ASCII 数字的已绑定账户；其余删除绑定，客户后续重新绑定。不会截断 11 位号码或从 13 位完整号码推断本地号码。历史提现和历史修改日志的新字段保持 NULL，历史提现使用 KakaPay 前需通过已有收款资料编辑补充手机号。

副本中的 972 个绑定账户，537 个符合回填条件、435 个需删除：5 位 1 个、8 位 1 个、11 位 427 个、12 位 1 个、13 位 5 个。306 笔历史提现全部为终态，升级不改变它们。以下聚合查询可在执行前单独预览实际影响，脚本不写死这些数量：

```sql
SELECT c.dial_code, CHAR_LENGTH(c.phone) AS national_length, COUNT(*) AS account_count
FROM nv_withdrawal_account a
JOIN nv_customer c ON c.id = a.customer_id
GROUP BY c.dial_code, CHAR_LENGTH(c.phone)
ORDER BY c.dial_code, national_length;
```

本次脚本不写入商户密钥或测试配置，不修改客户身份、余额、支付记录、银行映射、角色授权与现有配置。源 `qint_0917` 保持只读；完整副本在 Testcontainers 管理的 MySQL 8.0.37 中恢复后验证。该脚本替代本分支早期拆分的两份 KakaPay/手机号脚本，不要再串行执行旧文件。

验证已通过：完整副本升级后逐表比较 41 张表，除指定账户删除、联系方式回填及更新时间外，所有原有字段值和记录保持不变；重复执行在前置检查处失败且无数据变化。升级后的字段定义与当前完整初始化序列一致，保留原库两个额外的产品关联索引。另通过 MySQL 8.0.37 上的 3 项定向集成测试，覆盖新库与旧库的 KakaPay 约束、联系方式回填和历史提现保留。

### XingQiuPay 增量升级

完成上面的 KakaPay 升级及 [`2026-09-17-payment-bank-synchronization.sql`](payment/2026-09-17-payment-bank-synchronization.sql) 后，接入 XingQiuPay 执行 [`2026-09-18-add-xingqiupay.sql`](payment/2026-09-18-add-xingqiupay.sql)。它仅扩展支付通道、交易快照及银行映射的 Provider 约束，允许字符串 App ID 与空固定通道编码，不改现有记录、角色或凭证。应用启动不自动迁移。网关配置及联调状态见 [XingQiuPay 接入说明](../../../../../docs/channel/xingqiupay/README.md)。

### Provider 固定地址升级

完成上述升级后执行 [`2026-09-18-payment-provider-endpoints.sql`](payment/2026-09-18-payment-provider-endpoints.sql)，删除支付通道表的六项请求地址及旧地址/密钥配对约束。各操作密钥保持不变，查询是否启用仍取决于对应密钥；现存支付交易的地址与密钥快照均保留。后台仅填写独立密钥，不提供额外查询开关；编辑时留空保留旧密钥。

已只读核对 `qint_0917` 中现有商户的操作地址，与 Provider 目录一致。升级脚本在隔离的 MySQL 8.0.37 和 8.4 中验证通过，所有剩余配置值、独立密钥及交易快照保持不变；源副本未执行升级。充值、提现、重试、银行同步、配置保存及标准仓库测试已通过。

### 历史基线

上一版本生产基线为本地 `qint_0912` 的结构和数据（2026-09-12 核对，MySQL 8.0.37）。升级到 Issue #68–#69 当前版本时执行：

```bash
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/upgrade/baselines/2026-09-12-qint-0912-to-issue-69.sql
```

该脚本新增 `nv_customer.agent`（默认非代理）和 `active_time`（默认未知），补入代理维护权限、按钮、四种语言文案及 `customer:account:manage` 角色绑定，并在缺失时将 `WITHDRAWAL_DAILY_LIMIT` 初始化为 `1`。不推断历史代理、不回填历史活跃时间，不覆盖现有配置或管理员角色分配；重复执行保留后台后续维护的值。核对发现的两个额外产品关联索引和自定义角色均保留。请勿使用 `--force` 跳过前置检查或执行错误。

已在隔离的 MySQL 8.0.37 中恢复 `qint_0912` 快照验证：41 张表的原有字段值和记录全部保留，仅新增 9 条必要种子数据；1,998 个客户均默认非代理、历史活跃时间未知。连续执行两次无数据变化；模拟后台修改代理标记、活跃时间和每日提现次数后再次执行，也保留修改值。源库未执行升级。

较早的 `qint_0909_1` 基线仍使用对应的历史脚本，不要将两份脚本顺序执行：

```bash
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/upgrade/baselines/2026-09-12-qint-0909-1-to-issue-69.sql
```

脚本同时补入每日提现次数上限，缺失时默认 1；重复执行不会覆盖已调整的配置。

执行时停止应用并先完成数据库备份。SQL 成功后、重新启动应用前，使用部署环境的 Redis 运维工具清除 `sys:admin:menu-access-codes:*` 和 `sys:admin:menu-routes:*`，避免最长 30 分钟的旧 Admin 菜单缓存隐藏新增的代理维护入口。

## 银行列表查询历史字段

[payment/2026-09-17-payment-bank-synchronization.sql](payment/2026-09-17-payment-bank-synchronization.sql) 只适用于尚未增加银行查询字段的历史数据库。`qint_0922` 和 `qint_0928` 原始副本已有这些字段，不能重复执行。

当前版本由 Provider 代码维护查询地址，仅需在支持的支付通道中配置独立的银行列表查询密钥。每个 Provider 选取已启用且有该密钥的通道，按优先级降序、ID 升序取第一条。首次自动同步在启动 45 分钟后执行，之后每次完成后间隔 45 分钟。这些升级脚本不会写入商户凭据。
