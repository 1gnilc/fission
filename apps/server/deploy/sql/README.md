# 部署 SQL

本目录是当前版本数据库结构和基础数据的部署入口。应用启动时不会自动执行这些脚本；生产或本地首次部署需要由运维人员按顺序执行。集成测试会将同一组脚本加载到 Testcontainers 创建的临时 MySQL 8 数据库，以校验部署脚本与代码的一致性。

历史生产库使用 `upgrade/` 下与其明确基线匹配的增量脚本升级，不能用当前空库初始化序列代替。

## qint_0922 升级到 e78775d8

2026-09-22 只读核对的生产副本 `qint_0922` 已完成 KakaPay、提现联系方式和银行同步升级。此次只执行 [`2026-09-22-qint-0922-to-e78775d8.sql`](upgrade/2026-09-22-qint-0922-to-e78775d8.sql)，升级到 `main` 的 `e78775d8f59ef09cca49999aa7060a5825517fe4`：

```bash
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/upgrade/2026-09-22-qint-0922-to-e78775d8.sql
```

执行前停止应用写入并备份，使用 mysql 客户端且不加 `--force`。脚本仅扩展 XingQiuPay 约束并删除支付通道的六项地址配置，保留全部记录、独立密钥和交易地址快照。它替代此基线上的两份 `2026-09-18` 升级；不要重复执行这些旧脚本，也不要重跑 KakaPay 手机号修复、银行同步初始化或空库初始化。DDL 隐式提交，失败后应停止并检查，不能依靠事务整体回滚。完成 SQL 后部署匹配的新代码，旧代码不能继续使用已删除的地址字段。

数据库只能证明它与 `8304e724` / `8e56b0ba` 的数据库版本相容，不能唯一还原应用交付 SHA。版本证据、升级范围和隔离验证结果见 [qint_0922 核对记录](upgrade/2026-09-22-qint-0922-baseline.md)。

## 支付银行手动同步权限

部署手动同步入口前，执行 [`2026-09-22-payment-bank-synchronize-action.sql`](upgrade/2026-09-22-payment-bank-synchronize-action.sql)。若从 `qint_0922` 升级，先完成上述到 `e78775d8` 的结构升级，再执行本脚本。先备份并停止应用写入，使用 mysql 客户端且不加 `--force`。本脚本可重复执行，仅新增同步接口、按钮、文案及 `finance:payment-bank:manage` 角色的两项授权，不修改用户角色或支付数据。完成后清除部署 Redis 中的 `sys:admin:menu-access-codes:*` 和 `sys:admin:menu-routes:*` 缓存再启动应用。

“同步银行”按钮位于导入左侧，确认后同步执行。结果显示成功/失败的 Provider 数量，无可用同步来源时给出提示。复用定时任务的通道选择、锁、原子覆盖与失败后继续处理其他 Provider 的规则；不增加新的角色，不向 Admin 基线或只读依赖角色授权。

## DxPay 增量升级

完成 XingQiuPay 与 Provider 固定地址升级后，执行 [`2026-09-23-add-dxpay.sql`](upgrade/2026-09-23-add-dxpay.sql)。从 `qint_0922` 原始副本开始时，先完成上文到 `e78775d8` 的升级。本脚本仅扩展三张表的 Provider 约束，允许 `dxpay`，不新增业务字段、不写入商户或密钥、不修改银行数据和角色授权；可重复执行。银行 Excel 及后台配置见 [DxPay 接入说明](../../../../docs/channel/dxpay/README.md)。

## 收款与转账通道编码拆分

完成上述 DxPay 升级后，停止应用写入并执行 [`2026-09-24-split-payment-channel-codes.sql`](upgrade/2026-09-24-split-payment-channel-codes.sql)，再部署对应版本并启动应用。新建数据库直接使用当前初始化脚本，无需执行历史升级。不要在本次升级后重新执行旧的 XingQiuPay 配置约束迁移。

脚本将支付通道的旧编码原样复制到 `collection_channel_code` 和 `transfer_channel_code`，删除配置表中的旧列，保留 App ID 类型通道的空值及全部历史交易快照。完成后可分别修改两个编码，组合须在同一 Provider 内唯一。脚本可重复执行且不会重置后续修改；DDL 隐式提交，使用 mysql 客户端时不要加 `--force`。此次未向开发或生产数据库执行该脚本。

已在隔离 MySQL 中验证七个 Provider 的旧编码复制、空值及原有字段保留、历史交易快照不变、重复执行不覆盖修改，以及双编码组合唯一性。标准 `pnpm test`、完整 `pnpm verify:server`、Admin 测试、类型检查、生产构建、格式与 lint 均通过；此次未运行全栈浏览器测试。

## qint_0917 历史升级路径

历史生产基线 `qint_0917` 是生产环境的 1:1 副本，2026-09-17 核对，MySQL 8.0.37。从该基线开始的 KakaPay 与提现联系方式升级执行：

```bash
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/upgrade/2026-09-17-qint-0917-to-kakapay.sql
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

完成上面的 KakaPay 升级及 [`2026-09-17-payment-bank-synchronization.sql`](upgrade/2026-09-17-payment-bank-synchronization.sql) 后，接入 XingQiuPay 执行 [`2026-09-18-add-xingqiupay.sql`](upgrade/2026-09-18-add-xingqiupay.sql)。它仅扩展支付通道、交易快照及银行映射的 Provider 约束，允许字符串 App ID 与空固定通道编码，不改现有记录、角色或凭证。应用启动不自动迁移。网关配置及联调状态见 [XingQiuPay 接入说明](../../../../docs/channel/xingqiupay/README.md)。

### Provider 固定地址升级

完成上述升级后执行 [`2026-09-18-payment-provider-endpoints.sql`](upgrade/2026-09-18-payment-provider-endpoints.sql)，删除支付通道表的六项请求地址及旧地址/密钥配对约束。各操作密钥保持不变，查询是否启用仍取决于对应密钥；现存支付交易的地址与密钥快照均保留。后台仅填写独立密钥，不提供额外查询开关；编辑时留空保留旧密钥。

已只读核对 `qint_0917` 中现有商户的操作地址，与 Provider 目录一致。升级脚本在隔离的 MySQL 8.0.37 和 8.4 中验证通过，所有剩余配置值、独立密钥及交易快照保持不变；源副本未执行升级。充值、提现、重试、银行同步、配置保存及标准仓库测试已通过。

### 历史基线

上一版本生产基线为本地 `qint_0912` 的结构和数据（2026-09-12 核对，MySQL 8.0.37）。升级到 Issue #68–#69 当前版本时执行：

```bash
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/upgrade/2026-09-12-qint-0912-to-issue-69.sql
```

该脚本新增 `nv_customer.agent`（默认非代理）和 `active_time`（默认未知），补入代理维护权限、按钮、四种语言文案及 `customer:account:manage` 角色绑定，并在缺失时将 `WITHDRAWAL_DAILY_LIMIT` 初始化为 `1`。不推断历史代理、不回填历史活跃时间，不覆盖现有配置或管理员角色分配；重复执行保留后台后续维护的值。核对发现的两个额外产品关联索引和自定义角色均保留。请勿使用 `--force` 跳过前置检查或执行错误。

已在隔离的 MySQL 8.0.37 中恢复 `qint_0912` 快照验证：41 张表的原有字段值和记录全部保留，仅新增 9 条必要种子数据；1,998 个客户均默认非代理、历史活跃时间未知。连续执行两次无数据变化；模拟后台修改代理标记、活跃时间和每日提现次数后再次执行，也保留修改值。源库未执行升级。

较早的 `qint_0909_1` 基线仍使用对应的历史脚本，不要将两份脚本顺序执行：

```bash
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/upgrade/2026-09-12-qint-0909-1-to-issue-69.sql
```

脚本同时补入每日提现次数上限，缺失时默认 1；重复执行不会覆盖已调整的配置。

执行时停止应用并先完成数据库备份。SQL 成功后、重新启动应用前，使用部署环境的 Redis 运维工具清除 `sys:admin:menu-access-codes:*` 和 `sys:admin:menu-routes:*`，避免最长 30 分钟的旧 Admin 菜单缓存隐藏新增的代理维护入口。

## 脚本说明

`qint_0922` 和 `qint_0917` 分别使用上文明确的升级路径，不要混用。新建数据库直接使用下方初始化序列，无需执行历史升级脚本。

### `01_rbac.sql`

创建 RBAC 模块的当前表结构：

- `az_role`
- `az_permission`
- `az_menu`
- `az_user`
- `az_user_role`
- `az_role_permission`
- `az_role_menu`

该脚本使用 `CREATE TABLE IF NOT EXISTS`，可以重复执行。对于已存在的表，脚本不会修改字段、索引或约束，因此不能替代数据库迁移。

### `02_admin.sql`

创建并初始化系统管理模块：

- 创建 `sys_admin` 表；
- 创建内置 `admin` 角色；
- 创建默认 RBAC 用户和管理员账号；
- 创建默认 `Dashboard` 和隐藏的 `Profile` 菜单；
- 建立默认管理员与 `admin` 角色的绑定关系。

该脚本依赖 `01_rbac.sql`，可以重复执行。脚本不会覆盖已有默认管理员资料，并会确保默认管理员、RBAC 用户、内置角色及三者的有效关系存在；如果这些默认记录被逻辑删除，脚本会恢复其 `del` 状态，并恢复默认管理员的启用状态。它不会覆盖已有记录的密码或其他资料字段，也不能替代数据库迁移。

默认管理员凭据：

- 用户名：`admin`
- 初始密码：不在仓库文档中记录明文

首次登录后必须立即修改默认密码。不要在公网环境中保留默认凭据。

### `03_framework_permissions.sql`

初始化 Spring Boot 框架默认端点权限。当前包含 `*:/error`；日志中两个 `/error` handler 共享同一个 RequestMapping，因此只初始化一条权限记录。

### `04_rbac_permissions.sql`

初始化 RBAC 模块的 20 条 RequestMapping 权限。

### `05_admin_permissions.sql`

初始化系统后台管理员模块的 14 条 RequestMapping 权限。当前用户资料、角色码、按钮访问码、导航路由树、基本信息修改和密码修改共 6 项权限为非公开权限，并绑定到内置 `admin` 角色；其余登录传输和后台管理员管理权限保持原有公开策略。

三个权限脚本均依赖 `01_rbac.sql`。初始化记录的 `code` 和 `name` 为 `<HTTP method>:<path>`，`target_identifier` 为请求路径，`target_qualifier` 为 HTTP method。脚本按 `code` 判断是否已存在；`05_admin_permissions.sql` 会将上述 6 项当前用户权限规范化为非公开并幂等补齐 `admin` 角色绑定，其他既有权限记录保持原值。

### `06_i18n.sql`

创建 `sys_i18n` 动态国际化消息记录表，以全局 Message Key 标识消息并使用 `default`、`admin` 分类限定语言包范围；迁移默认菜单标题 key，初始化中英文菜单翻译、`System` / `I18nMessage` 两级菜单、内置 `i18n:manager` 角色和国际化消息接口权限。bundle 权限绑定内置 `admin` 基线角色，查询与维护权限只绑定到 `i18n:manager`；本脚本不为任何 Admin User 自动绑定该管理角色。重复执行不会覆盖已存在的翻译值。

### `07_rbac_admin.sql`

初始化后台管理员、角色、权限和菜单管理能力：

- 为权限和菜单补齐固有的 `built_in` 属性；
- 创建内置 `rbac:manager` 角色，并将 RBAC 与后台管理员管理接口统一收紧为非公开；
- 初始化四个管理页面、15 个按钮菜单及中英文动态菜单标题；
- 将管理权限和菜单绑定 `rbac:manager`；
- 将框架、后台管理员、RBAC、国际化端点权限及系统基础菜单标记为内置资源。

该脚本依赖 `01_rbac.sql` 至 `06_i18n.sql`。它可以在当前空库结构上重复执行，也可以幂等补齐上一版 `az_permission` 和 `az_menu` 缺少的 `built_in` 字段；它不是通用迁移框架，不处理其他历史结构差异。重复执行不会覆盖已有动态翻译值。

### `08_customer.sql`

创建 `nv_customer`、`nv_team_customer` 表及内置 `customer` 角色；Customer 支持独立的真实客户和代理分类、可空的全产品 Daily Earning Rate Override，并在离线转在线时同步持久记录活跃时间和网络信息，以及是否曾成功购买过 Earning Product。脚本同时初始化一个无推荐人的顶层 Customer，作为首个邀请分支的根节点，并为每个未删除且 RBAC 身份仍有效的 Customer 幂等补齐缺失的有效 `customer` 角色绑定；Customer 是否启用不影响该基线绑定。

默认 Mobile Customer 凭据：国家区号 `234`、手机号 `80666888`、初始密码不在仓库文档中记录、邀请码 `666888`。邀请码只在首次创建该顶层 Customer 时赋值，后续重跑保留其既有不可变值。该账号仅作为邀请根节点，不代表绕过邀请码的注册路径；新 Customer 仍必须提交有效邀请码注册。

### `09_customer_permissions.sql`

初始化 Customer 注册、登录、刷新、退出四条公开权限，以及绑定到 `customer` 角色的当前信息查询权限。本脚本不创建菜单，依赖 `08_customer.sql`。

### `10_image.sql`

创建 `sys_image` 托管图片表，统一将 Admin 与 Customer 的 `avatar` 字段定义为 S3 对象键，并清理开发阶段遗留的绝对 URL。脚本还会初始化图片直传、确认、分页和删除权限，创建内置 `image:manager` 角色及图片管理菜单，但不为任何 Admin User 自动绑定该管理角色。Admin 与 Customer 基线角色只能请求签名和确认上传，图片列表与删除只授予 `image:manager`。

### `11_customer_finance.sql`

创建 typed Setting、Setting Log 和 Customer Balance Ledger，并初始化 `REG_GIFT_AMOUNT=0.00`。

### `12_customer_operations.sql`

初始化 Reg Setting、Setting Log 和 Customer 管理的后端权限、菜单、按钮访问码及动态菜单标题，包括独立的代理分类维护入口；并补齐 Customer 自助、在线状态和 Team API 权限。Customer 管理作为顶层 `/customer` 目录，客户列表位于 `/customer/list`；旧的 Customer 根页面身份会按菜单类型不可变规则退出使用。管理角色及其 grants 统一由 `21_admin_capability_roles.sql` 维护。

### `13_customer_deposit.sql`

创建 Payment Channel、充值金额选项、Customer Deposit、同时承载收款与转账的 Payment Transaction，以及 Provider Callback Log 数据结构；逐项补齐 10 个默认充值金额。Payment Transaction 的 Transfer Attempt 快照包含 Provider Bank Code。Payment Channel 的三组 Query Capability 默认为空，Priority 默认为 `0`，且不写入任何默认商户或密钥；所有运行配置必须由授权管理员单独维护。

### `14_customer_referral.sql`

创建推荐等级与层级奖励基础数据，并补齐 Customer 是否已有成功充值的持久化状态。

### `15_customer_withdrawal.sql`

创建 Payment Bank、Payment Provider Bank Code、每个 Customer 最多一个的 Withdrawal Account、提现金额选项、Withdrawal、Withdrawal Recipient Change Log 数据结构，以及 Withdrawal Submission Window 和 Work Schedule Setting。Payment Bank 以服务端派生的 Symbol 合并银行身份，Provider Bank Code 决定兼容 Payment Channel；本模型不保留全局 Bank Code 或 Channel Tag。

### `16_payment_banks.sql`

Payment Bank 在新部署中保持为空。Finance Admin 通过带 Payment Provider 的原子导入按 Bank Name 派生 Symbol，创建银行身份或为现有银行补充 Provider Bank Code；脚本不写入默认路由数据。

### `17_customer_finance_permissions.sql`

初始化 Customer Finance、充值、提现、账本和推荐设置的 Permission 与 Menu 资源。充值记录与提现记录归属 Customer 管理目录，Finance 目录保留 Payment Channel、充值金额、Payment Bank、提现金额、余额账本和推荐等级等页面；管理角色及其 grants 统一由 `21_admin_capability_roles.sql` 维护。

### `18_content.sql`

创建 Banner、News、Announcement、Announcement Recipient、About Us 与 Customer Support Setting 数据结构；Announcement 包含 `ALL_CUSTOMERS` / `SPECIFIC_CUSTOMERS` Scope 和最近发布时间，允许同时启用多条公告。接收者搜索按国际区号和本地手机号前缀匹配，并复用 Customer Phone Identity 唯一索引。公开的 Applicable List 接口按 Targeted 优先、同 Scope 内最近发布时间及 ID 倒序返回全部可访问公告。脚本初始化内容管理和客户支持的 Permission/Menu 资源，角色关系由 `21_admin_capability_roles.sql` 维护。

### `19_market.sql`

创建 Product Category、Product、Customer Earning Product Order 和 Customer Earning Product Ledger Entry 表，初始化 Admin 菜单、中英文菜单标题，以及 Admin 与 Customer Market API Permission。Market 管理角色关系由 `21_admin_capability_roles.sql` 维护。Market 关系使用保留查找索引的标识符，不建立数据库外键；引用存在性与关联写入由拥有行为的 Market module 校验并在同一事务提交。Product Category 与未使用 Product 由专用 Mapper 物理删除。

`06_i18n.sql`、`07_rbac_admin.sql`、`10_image.sql`、`12_customer_operations.sql`、`17_customer_finance_permissions.sql`、`18_content.sql` 和 `19_market.sql` 会把 Admin 中使用分页表格的 22 个顶层列表页规范化为页面缓存路由；设置、详情、可编辑规则及嵌套 Drawer 表格不启用页面缓存。重复执行这些脚本会恢复各自内置菜单的 `keep_alive` 规范值。

### `20_admin_operations.sql`

初始化运营统计 Permission 和三个现有 Admin User。账号与 Role 分离，本脚本只确保三个账号保留 mandatory `admin` Baseline Role，不再创建岗位角色或维护普通业务角色绑定：

- `qi176531`
- `qi1767643`
- `qi298743`

首次初始化使用需求指定的默认密码；重复执行恢复账号与 mandatory Baseline Role，但不清除、恢复或替换任何普通 Role assignment。首次登录后必须立即修改默认密码。

### `20_lottery.sql`

创建抽奖期次、奖项、号码和中奖记录及事务调度锁，初始化抽奖 Permission/Menu。新号码由 6 位数字和大写字母随机组合，同期唯一；号码同时覆盖注册客户参与和虚拟中奖展示，但只有注册客户参与计入真实参与次数。该脚本在最终角色目录之前执行；现有库的增量步骤见 [抽奖升级说明](upgrade/2026-09-26-lottery.md)，已部署号码表使用 [号码升级脚本](upgrade/2026-09-28-lottery-number.sql)，保留已发出的号码及中奖关联。

### `21_admin_capability_roles.sql`

作为当前 Admin 内置角色目录的最终权威来源，创建并精确同步 31 个 built-in Role（2 个 Baseline、29 个模块级 Management Role）、219 条 Role-Permission 和 162 条 Role-Menu。每个模块角色自包含完成职责所需的查询、菜单、按钮和有界跨模块只读依赖。脚本检测到全新空库状态时，会给 Default Admin 一次性绑定全部 29 个 Management Role；`customer` Customer Baseline 和迁移专用 Custom Role不在该集合中。只要 Default Admin 曾有任一目标角色绑定，重复执行就不会重新授权，因此之后人工解除的角色保持解除。脚本不创建迁移专用 Custom Role，也不修改其他 Custom Role 或普通 Admin User assignment。若仍检测到 active Legacy Role 或目标目录外的其他 active built-in Role，脚本会在持久写入前拒绝，已有数据库必须先完成受控迁移或修复。精确目录由本脚本维护，并由 [`admin_capability_role_expected_catalog.txt`](../../fission-core/src/test/resources/sql/fixture/admin_capability_role_expected_catalog.txt) 固定测试预期；后续新增 Admin 接口或功能先按 [`docs/role/role-design.md`](../../../../docs/role/role-design.md) 归类。

## 首次部署

准备一个空的 MySQL 8 数据库，并按以下顺序执行：

```bash
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/01_rbac.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/02_admin.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/03_framework_permissions.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/04_rbac_permissions.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/05_admin_permissions.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/06_i18n.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/07_rbac_admin.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/08_customer.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/09_customer_permissions.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/10_image.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/11_customer_finance.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/12_customer_operations.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/13_customer_deposit.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/14_customer_referral.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/15_customer_withdrawal.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/16_payment_banks.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/17_customer_finance_permissions.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/18_content.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/19_market.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/20_admin_operations.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/20_lottery.sql
mysql --host=<host> --user=<user> --password --database=<database> \
  < deploy/sql/21_admin_capability_roles.sql
```

执行前确认目标数据库：

```sql
SELECT DATABASE();
```

执行完成后至少确认以下对象存在：

```sql
SHOW TABLES;
SELECT id, username, status FROM sys_admin
WHERE username IN ('admin', 'qi176531', 'qi298743') AND del = 0;
SELECT id, code, built_in FROM az_role
WHERE code IN (
    'admin', 'customer', 'rbac:manager', 'customer:account:manage',
    'customer:withdrawal-account:manage', 'finance:deposit:view',
    'finance:withdrawal:review', 'content:banner:manage'
) AND del = 0;
SELECT name, value FROM nv_setting WHERE name = 'REG_GIFT_AMOUNT';
SELECT name, value FROM nv_setting
WHERE name = 'NORMAL_REGISTRATION_COUNTRY_CODES';
SELECT id, code, built_in FROM az_role
WHERE code = 'statistics:viewer' AND del = 0;
SELECT COUNT(*) AS active_built_in_role_count
FROM az_role WHERE del = 0 AND built_in = 1;
SELECT code FROM az_role
WHERE code IN (
    'setting:manager', 'business-setting:manager', 'support:manager',
    'customer:manager', 'finance:manager', 'deposit:manager',
    'deposit:operator', 'withdrawal:manager', 'content:manager',
    'market:manager', 'payment-channel:viewer'
) AND del = 0;
SELECT role.code AS role_code, permission.code AS permission_code
FROM az_role_permission binding
JOIN az_role role ON role.id = binding.role_id AND role.del = 0
JOIN az_permission permission
  ON permission.id = binding.permission_id AND permission.del = 0
WHERE role.code IN ('finance:withdrawal:review', 'finance:withdrawal:execute')
  AND permission.code = 'POST:/withdrawal-admin/pending-count'
  AND binding.del = 0
ORDER BY role.code;
SELECT name, path, component
FROM az_menu
WHERE keep_alive = 1 AND del = 0
ORDER BY name;
```

## 幂等性边界

所有脚本都支持在当前版本结构上重复执行，但幂等只表示重复执行不会重复建表或重复插入默认数据：

- `01_rbac.sql` 不会升级已有表结构；
- `02_admin.sql` 不会覆盖已有管理员资料或密码，但会恢复默认记录的逻辑删除状态和默认管理员的启用状态；
- `03_framework_permissions.sql` 和 `04_rbac_permissions.sql` 不会覆盖已有权限记录；
- `05_admin_permissions.sql` 会规范化 6 项当前用户权限的公开状态并补齐有效 `admin` 角色绑定，其他已有权限字段保持不变；
- `06_i18n.sql` 会恢复国际化内置角色和菜单，但不会为 Admin User 恢复该角色，也不会覆盖已有翻译值；
- `07_rbac_admin.sql` 会补齐 `built_in` 字段、恢复 RBAC 管理内置资源与关系并收紧管理接口公开状态，但不会为 Default Admin 恢复 `rbac:manager`；
- `08_customer.sql` 会创建 Customer、客户团队成员关系、每小时活动事实及其约束，补齐真实客户、代理和活跃时间字段及统计索引，初始化或恢复顶层 Customer `234/80666888`，恢复内置 `customer` 角色，并为所有未删除且 RBAC 身份仍有效的 Customer 幂等补齐缺失的有效角色绑定；
- `09_customer_permissions.sql` 会恢复四条 Customer 权限和当前信息角色绑定，不创建菜单；
- `10_image.sql` 会恢复图片表和内置图片管理资源，但不会为 Admin User 恢复 `image:manager`，并清理头像字段中的开发阶段绝对 URL；
- `11_customer_finance.sql` 会恢复 Reg Gift 与正常注册国家/地区 Setting，但不会覆盖已有 Setting 值或 Customer Balance Ledger；
- `12_customer_operations.sql` 会恢复 Setting、Customer 和 Team 的 Permission/Menu 资源，但不创建管理角色或用户绑定，也不会覆盖已有动态翻译值；
- `13_customer_deposit.sql` 至 `16_payment_banks.sql` 会恢复缺失的当前结构、Setting 和基础选项，不会写入 Payment Channel 密钥，也不会重复插入已有业务记录或 Payment Bank 路由；
- `17_customer_finance_permissions.sql` 会恢复 Finance、充值、提现、账本和推荐设置的 Permission/Menu 资源，但不创建管理角色或用户绑定；
- `18_content.sql` 会恢复 Content 与 Customer Support 的当前结构、Setting 和 Permission/Menu 资源，但不创建管理角色或用户绑定，也不会覆盖已有动态翻译值或内容数据；
- `19_market.sql` 会恢复 Market Permission/Menu 资源，但不创建管理角色或用户绑定，也不会覆盖已有动态翻译值或删除 Market 业务数据；
- `06_i18n.sql`、`07_rbac_admin.sql`、`10_image.sql`、`12_customer_operations.sql`、`17_customer_finance_permissions.sql`、`18_content.sql` 和 `19_market.sql` 会恢复各自内置菜单的 `keep_alive` 规范值，确保只有声明的 22 个顶层分页列表页启用页面缓存；
- `20_admin_operations.sql` 会恢复运营统计 Permission、三个指定 Admin User 及其 mandatory `admin`，但不维护普通 Role assignments；
- `21_admin_capability_roles.sql` 会精确恢复 31 个 built-in Role、219 条 Role-Permission 和 162 条 Role-Menu，并保持 Custom Role 与普通用户绑定不变；仅在全新空库状态下为 Default Admin 一次性绑定全部 29 个 Management Role，重复执行不恢复后来解除的角色；若发现 active Legacy Role 或目标目录外的其他 active built-in Role则拒绝执行，避免 current-schema 初始化掩盖未迁移角色或删除普通用户绑定；
- 脚本不会删除额外的业务数据；
- 历史版本升级、字段变更和索引变更仍需专门的迁移脚本。

## 自动化测试

使用部署脚本的模块会在各自 `pom.xml` 中将所需 SQL 复制到测试 classpath：

```text
deploy/sql/<script>.sql -> sql/schema/<script>.sql
```

当前测试加载方式如下：

- `gnilc-auth-rbac` 的 `RbacSchemaIT` 验证 `01_rbac.sql`、`03_framework_permissions.sql` 和 `04_rbac_permissions.sql`，其他模块集成测试只加载 `01_rbac.sql`；
- `fission-core` 的 Schema 集成测试验证 `02_admin.sql`、`05_admin_permissions.sql` 至 `21_admin_capability_roles.sql`，包括角色精确矩阵、空库 Default Admin 全角色绑定、结构约束与整套脚本重复执行；共享应用集成测试按 `01` 至 `21` 顺序初始化；
- `fission-core` 的 API 测试恢复基线数据时会重新执行 `02_admin.sql` 至 `21_admin_capability_roles.sql`，并由测试基线显式授予测试管理员所需的 `rbac:manager`，保留最小权限授权证据；
- `fission-bootstrap` 会复制并按 `01` 至 `21` 顺序执行部署 SQL，以验证最终应用组合、空库授权和启动。

测试数据库固定为 Testcontainers 创建的 `gnilc_auth_test`，测试不会使用 H2、本机 MySQL、开发数据库或共享数据库。

```bash
# Docker-free 快速测试，不执行部署 SQL
mvn test

# 完整测试，使用 MySQL 8 和 Redis 8 Testcontainers
mvn verify
```

## 安全要求

- 不要把数据库密码写入 SQL、文档、脚本参数或提交记录；使用客户端交互式密码输入或安全的凭据管理方式。
- Admin 当前用户相关的 6 项权限默认要求 `admin` 角色；Customer 自助接口要求 `customer` 角色；Admin 业务能力由 `21_admin_capability_roles.sql` 中的模块级 Management Role 组合提供；后台用户、角色、权限和菜单管理接口要求 `rbac:manager`；只有注册、登录、刷新和退出等会话端点保持公开访问。
- 不要在共享数据库或未备份的现有数据库上试运行初始化脚本。
- 自动化测试只能连接由 Testcontainers 管理的临时数据库。
- 本目录只处理 MySQL 结构和基础数据，不负责 Redis 初始化。

### Payment Bank synchronization upgrade

`upgrade/2026-09-17-payment-bank-synchronization.sql` is a historical step for databases that do not yet have bank-query configuration. The `qint_0922` baseline already contains those fields and must not rerun it. Under the current fixed-endpoint model, configure the independent Bank List Query Secret for a supported Provider; the Provider code owns its URL. Each run selects the first enabled channel with that secret per Provider, ordered by priority descending and ID ascending. The first scheduled run is 45 minutes after startup, followed by a 45-minute delay after each run. These upgrades supply no merchant credentials.
