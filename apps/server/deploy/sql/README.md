# 部署 SQL

本目录是当前版本数据库结构和基础数据的部署入口。应用启动时不会自动执行这些脚本；生产或本地首次部署需要由运维人员按顺序执行。集成测试会将同一组脚本加载到 Testcontainers 创建的临时 MySQL 8 数据库，以校验部署脚本与代码的一致性。

## 脚本说明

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
- 密码：`123456`

首次登录后必须立即修改默认密码。不要在公网环境中保留默认凭据。

### `03_framework_permissions.sql`

初始化 Spring Boot 框架默认端点权限。当前包含 `*:/error`；日志中两个 `/error` handler 共享同一个 RequestMapping，因此只初始化一条权限记录。

### `04_rbac_permissions.sql`

初始化 RBAC 模块的 20 条 RequestMapping 权限。

### `05_admin_permissions.sql`

初始化系统后台管理员模块的 14 条 RequestMapping 权限。当前用户资料、角色码、按钮访问码、导航路由树、基本信息修改和密码修改共 6 项权限为非公开权限，并绑定到内置 `admin` 角色；其余登录传输和后台管理员管理权限保持原有公开策略。

三个权限脚本均依赖 `01_rbac.sql`。初始化记录的 `code` 和 `name` 为 `<HTTP method>:<path>`，`target_identifier` 为请求路径，`target_qualifier` 为 HTTP method。脚本按 `code` 判断是否已存在；`05_admin_permissions.sql` 会将上述 6 项当前用户权限规范化为非公开并幂等补齐 `admin` 角色绑定，其他既有权限记录保持原值。

### `06_i18n.sql`

创建 `sys_i18n` 动态国际化消息记录表，以全局 Message Key 标识消息并使用 `default`、`admin` 分类限定语言包范围；迁移默认菜单标题 key，初始化中英文菜单翻译、`System` / `I18nMessage` 两级菜单、内置 `i18n:manager` 角色和国际化消息接口权限。bundle 权限绑定内置 `admin` 基线角色，查询与维护权限只绑定 `i18n:manager`，默认 `admin` 账号额外获得该角色。重复执行不会覆盖已存在的翻译值。

### `07_rbac_admin.sql`

初始化后台管理员、角色、权限和菜单管理能力：

- 为权限和菜单补齐固有的 `built_in` 属性；
- 创建内置 `rbac:manager` 角色，并将 RBAC 与后台管理员管理接口统一收紧为非公开；
- 初始化四个管理页面、15 个按钮菜单及中英文动态菜单标题；
- 将管理权限和菜单绑定 `rbac:manager`，并为默认 `admin` 账号授予该角色；
- 将框架、后台管理员、RBAC、国际化端点权限及系统基础菜单标记为内置资源。

该脚本依赖 `01_rbac.sql` 至 `06_i18n.sql`。它可以在当前空库结构上重复执行，也可以幂等补齐上一版 `az_permission` 和 `az_menu` 缺少的 `built_in` 字段；它不是通用迁移框架，不处理其他历史结构差异。重复执行不会覆盖已有动态翻译值。

### `08_customer.sql`

创建 `nv_customer`、`nv_team_customer` 表及内置 `customer` 角色；Customer 支持可空的全产品 Daily Earning Rate Override，并持久记录是否曾成功购买过 Earning Product。脚本同时初始化一个无推荐人的顶层 Customer，作为首个邀请分支的根节点，并为每个未删除且 RBAC 身份仍有效的 Customer 幂等补齐缺失的有效 `customer` 角色绑定；Customer 是否启用不影响该基线绑定。

默认 Mobile Customer 凭据：国家区号 `234`、手机号 `80666888`、密码 `aA80666888..`、邀请码 `666888`。邀请码只在首次创建该顶层 Customer 时赋值，后续重跑保留其既有不可变值。该账号仅作为邀请根节点，不代表绕过邀请码的注册路径；新 Customer 仍必须提交有效邀请码注册。

### `09_customer_permissions.sql`

初始化 Customer 注册、登录、刷新、退出四条公开权限，以及绑定到 `customer` 角色的当前信息查询权限。本脚本不创建菜单，依赖 `08_customer.sql`。

### `10_image.sql`

创建 `sys_image` 托管图片表，统一将 Admin 与 Customer 的 `avatar` 字段定义为 S3 对象键，并清理开发阶段遗留的绝对 URL。脚本还会初始化图片直传、确认、分页和删除权限，创建内置 `image:manager` 角色及图片管理菜单，并把该角色授予默认 Admin User。Admin 与 Customer 基线角色只能请求签名和确认上传，图片列表与删除只授予 `image:manager`。

### `11_customer_finance.sql`

创建 typed Setting、Setting Log 和 Customer Balance Ledger，并初始化 `REG_GIFT_AMOUNT=0.00`。

### `12_customer_operations.sql`

初始化 Reg Setting、Setting Log 和 Customer 管理的内置角色、后端权限、菜单、按钮访问码及中英文动态菜单标题，并补齐 Customer 自助、在线状态和 Team API 权限。Customer 管理作为顶层 `/customer` 目录，客户列表位于 `/customer/list`；旧的 Customer 根页面身份会按菜单类型不可变规则退出使用。默认 `admin` 账号获得 `setting:manager` 和 `customer:manager` 角色。

### `13_customer_deposit.sql`

创建 Payment Channel、充值金额选项、Customer Deposit、同时承载收款与转账的 Payment Transaction，以及 Provider Callback Log 数据结构；逐项补齐 10 个默认充值金额。Payment Transaction 的 Transfer Attempt 快照包含 Provider Bank Code。Payment Channel 的三组 Query Capability 默认为空，Priority 默认为 `0`，且不写入任何默认商户或密钥；所有运行配置必须由授权管理员单独维护。

### `14_customer_referral.sql`

创建推荐等级与层级奖励基础数据，并补齐 Customer 是否已有成功充值的持久化状态。

### `15_customer_withdrawal.sql`

创建 Payment Bank、Payment Provider Bank Code、每个 Customer 最多一个的 Withdrawal Account、提现金额选项、Withdrawal、Withdrawal Recipient Change Log 数据结构，以及 Withdrawal Submission Window 和 Work Schedule Setting。Payment Bank 以服务端派生的 Symbol 合并银行身份，Provider Bank Code 决定兼容 Payment Channel；本模型不保留全局 Bank Code 或 Channel Tag。

### `16_payment_banks.sql`

Payment Bank 在新部署中保持为空。Finance Admin 通过带 Payment Provider 的原子导入按 Bank Name 派生 Symbol，创建银行身份或为现有银行补充 Provider Bank Code；脚本不写入默认路由数据。

### `17_customer_finance_permissions.sql`

初始化 Customer Finance、充值、提现、账本和推荐设置的权限、菜单及默认管理员关系。充值记录与提现记录归属 Customer 管理目录，Finance 目录保留 Payment Channel、充值金额、Payment Bank、提现金额、余额账本和推荐等级等页面；提现待处理数量权限绑定 `finance:manager`。

### `18_content.sql`

创建 Banner、News、Announcement、Announcement Recipient、About Us 与 Customer Support Setting 数据结构；Announcement 包含 `ALL_CUSTOMERS` / `SPECIFIC_CUSTOMERS` Scope 和最近发布时间，允许同时启用多条公告。接收者搜索按国际区号和本地手机号前缀匹配，并复用 Customer Phone Identity 唯一索引。公开的 Applicable List 接口按 Targeted 优先、同 Scope 内最近发布时间及 ID 倒序返回全部可访问公告。脚本同时初始化内容管理和客户支持的角色、权限、菜单及默认管理员关系。

### `19_market.sql`

创建 Product Category、Product、Customer Earning Product Order 和 Customer Earning Product Ledger Entry 表，初始化 Market 管理角色、Admin 菜单、中英文菜单标题，以及 Admin 与 Customer Market API 权限。Market 关系使用保留查找索引的标识符，不建立数据库外键；引用存在性与关联写入由拥有行为的 Market module 校验并在同一事务提交。Product Category 与未使用 Product 由专用 Mapper 物理删除。

`06_i18n.sql`、`07_rbac_admin.sql`、`10_image.sql`、`12_customer_operations.sql`、`17_customer_finance_permissions.sql`、`18_content.sql` 和 `19_market.sql` 会把 Admin 中使用分页表格的 21 个顶层列表页规范化为页面缓存路由；设置、详情、可编辑规则及嵌套 Drawer 表格不启用页面缓存。重复执行这些脚本会恢复各自内置菜单的 `keep_alive` 规范值。

### `20_admin_operations.sql`

创建内置 `deposit:manager`、`deposit:operator`、`withdrawal:manager`、`business-setting:manager` 和 `customer-ledger:viewer` 小范围角色，按固定权限和菜单集合维护其授权；其中 `withdrawal:manager` 包含提现待处理数量权限。脚本同时初始化三个 Admin User：

- `qi176531`：业务管理员，拥有 Customer、Finance、Content、Market 和指定业务设置能力，不包含 RBAC、i18n、图片管理等技术维护角色；
- `qi1767643`：运营管理员，拥有 Customer、Content、Market、指定业务设置、客户充值、客户提现和客户账本查看能力；提现流程可以读取可用支付通道，但不能查看或维护支付通道配置、充值金额选项、支付银行和提现金额选项；
- `qi298743`：业务员，仅拥有 Customer 管理、客户充值记录和客户提现记录能力。

三个账号同时保留所有 Admin User 必需的 `admin` 基线角色。首次初始化使用需求指定的默认密码；重复执行只恢复账号和固定角色范围，不覆盖已有密码或资料。首次登录后必须立即修改默认密码。

- `qi176531` 默认密码：`2VDx5wNHjyg`
- `qi1767643` 默认密码：`vtKbN3pn8nQ2J4`
- `qi298743` 默认密码：`TAPA4ZMFqtA`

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
    'admin', 'customer', 'setting:manager', 'customer:manager',
    'deposit:manager', 'withdrawal:manager', 'business-setting:manager'
) AND del = 0;
SELECT name, value FROM nv_setting WHERE name = 'REG_GIFT_AMOUNT';
SELECT name, value FROM nv_setting
WHERE name = 'NORMAL_REGISTRATION_COUNTRY_CODES';
SELECT id, code, built_in FROM az_role
WHERE code = 'statistics:viewer' AND del = 0;
SELECT id, code FROM az_role WHERE code = 'market:manager' AND del = 0;
SELECT role.code AS role_code, permission.code AS permission_code
FROM az_role_permission binding
JOIN az_role role ON role.id = binding.role_id AND role.del = 0
JOIN az_permission permission
  ON permission.id = binding.permission_id AND permission.del = 0
WHERE role.code IN ('finance:manager', 'withdrawal:manager')
  AND permission.code = 'POST:/withdrawal-admin/pending-count'
  AND binding.del = 0
ORDER BY role.code;
SELECT name, path, component
FROM az_menu
WHERE keep_alive = 1 AND del = 0
ORDER BY name;
```

## 已有数据库升级

本目录只维护当前版本的空库初始化脚本。本次已有数据库升级使用项目根目录 `.output/incremental.sql`，基线固定为 Git 提交 `a8123bd477e18b7073ad71487b9af932f229570c`。该脚本不保证幂等；执行前必须停止应用写入并完成数据库备份，不得通过重复执行空库建表脚本替代迁移。

`.output` 是不进入 Git 的外部发布制品目录；普通 commit 或 PR 不会携带迁移文件。交付本次版本时必须单独附带 `.output/incremental-sql.zip` 和 `.output/SHA256SUMS`，并按以下顺序操作：

1. 从受控发布制品取得 ZIP 与校验清单，在同一目录执行 `grep ' incremental-sql.zip$' SHA256SUMS | shasum -a 256 -c -`。
2. 解压后执行 `grep ' incremental.sql$' SHA256SUMS | shasum -a 256 -c -`，并核对文件头声明的固定基线。
3. 停止应用写入、完成数据库备份并确认目标数据库。
4. 只执行一次 `incremental.sql`；失败时从备份恢复，不得在部分成功的数据库上重跑。
5. 执行发布验收查询后再恢复应用写入。

以提交 `22f661437d0bfe82dd09e53f1af31bc388dc9730` 为起点的增量 SQL 统一位于 `deploy/changeset/260826-22f66143/`，按文件名前缀 `00`、`01`、`02`、`03`、`04` 顺序执行且不承诺重复执行幂等。`00_remove_unmapped_withdrawal.sql` 是针对 `qint_0826` 中无法关联 Payment Bank 的历史 Withdrawal 的一次性清理；`PaymentChannelQueryConfigurationIncrementalMigrationIT` 和 `PaymentBankIncrementalMigrationIT` 分别直接执行该目录中的 Query Configuration 与 Payment Bank 来源文件；发布打包时必须保持同一顺序。

`03_payment_sub_transaction_and_financial_amount.sql` 将 Platform Currency 金额列统一为 `DECIMAL(23,6)`，新增 SHPay 的 Provider App ID 配置与 Payment Transaction 快照，使用 Deposit Paid Amount 替换持久化 Deposit Credit，创建不可变 Payment Sub-Transaction 并关联 Provider Callback Log，移除 Customer Ledger 的通用 `(customer_id, type, ref)` 唯一索引，并把既有 Deposit、Gift 和 Referral Reward Ledger 引用迁为 Deposit ID。该文件还为历史已完成 Collection 与最终 Transfer 回填 Sub-Transaction，并为 Withdrawal 与 Transfer 金额增加整数约束。

`04_customer_product_purchase_qualification.sql` 为 Customer 新增永久的产品购买标记，并根据全部历史 Customer Earning Product Order 回填；Product Order 是否已过期不影响该标记。新 Purchase 在同一事务中置位，Withdrawal 提交由后端据此校验，Mobile 继续展示后端返回的 VIP 提示而不维护独立资格状态。

以提交 `454dbbe6d2f1fd6c227d8eafb2ab929ad84f93d1` 为起点的本次增量 SQL 位于 `deploy/changeset/260828-454dbbe6/`，必须按 `00_customer_statistics_and_support.sql`、`01_payment_administration.sql`、`02_pending_work.sql`、`03_admin_list_keep_alive.sql` 顺序执行，且同样是一次性、非幂等迁移。四个文件头均声明完整基线 SHA，并在首个持久变更前校验必要 Admin、角色、菜单、权限和目标对象不存在或仍保持基线状态。

`00_customer_statistics_and_support.sql` 新增 Real Customer Classification、每 Customer/UTC 小时唯一的长期活动事实、正常注册国家/地区 Setting、运营统计索引，以及 `statistics:viewer`、客户管理和统计权限，并为四个指定管理员绑定统计查看角色。统计查看员继续使用 `/dashboard`，由 Admin 根据角色加载 Statistics Dashboard。既有 Customer（包括顶层邀请根账号）全部保留默认真实分类，活动历史从迁移完成后开始，不进行历史回填。

`01_payment_administration.sql` 新增支付交易分页权限与菜单、支付交易和 Provider Bank Code 查询索引，把共享回调证据按钮移动到 Customer 目录，并向 `withdrawal:manager` 授予现有全局回调日志和负载权限。该权限模型按已确认边界不隔离充值与提现回调证据。

`02_pending_work.sql` 新增非公开的提现待处理数量权限，并同时绑定 `finance:manager` 与 `withdrawal:manager`，供 Admin 在拥有提现菜单时轮询 Pending Withdrawal 数量。

`03_admin_list_keep_alive.sql` 为 21 个使用分页表格的顶层 Admin 列表页启用页面缓存。脚本在更新前逐项校验菜单名称、路径、组件、类型、启用状态、逻辑删除状态和 `keep_alive=0`；任一菜单偏离声明基线都会终止迁移。执行成功后必须清理 Redis 中全部 `sys:admin:menu-routes:*` 缓存，并让已登录 Admin 客户端重新加载或重新登录，再验证路由元数据和页面状态保留行为。

以提交 `8201175883576466224f58058a3546ab5d35790c` 为起点的增量 SQL 位于 `deploy/changeset/260830-82011758/`。`00_remove_market_foreign_keys.sql` 一次性移除 Product、Customer Earning Product Order 和 Customer Earning Product Ledger Entry 的全部六个外键，保留既有行与查找索引，并补充原先由 MySQL 外键隐式提供的 Product 查找索引；该脚本不承诺重复执行幂等。

本次功能迁移会为既有 Payment Channel 增加三组可空 Query Capability 和默认值为 `0` 的 Priority；现有记录不推导或回填 Query Endpoint/Secret。它还会从现有 Payment Bank 名称派生唯一 Symbol，把旧 Bank Code 同时迁为 NekPay 与 WatchPay 的 Provider Bank Code，为 Withdrawal 回填 Payment Bank ID，并把 Transfer 使用的旧编码冻结为 Payment Transaction 的 Provider Bank Code。迁移在任何持久 DDL 前输出完整预检清单；重复 Symbol、无法关联的 Withdrawal/Recipient Change Log、无法回填的 Transfer 或未知 Provider 都会显式中止，必须先完成受控数据修复。ASCII 名称由 SQL `UPPER` 安全派生；非 ASCII 名称会输出 `BANK_SYMBOL_OVERRIDE_REQUIRED`，运维须用运行时相同的 Java `Locale.ROOT` 规则计算精确 Symbol，并在同一 MySQL 会话先设置 `@payment_bank_symbol_overrides = JSON_OBJECT('<paymentBankId>', '<symbol>', ...)` 后重新执行原始迁移文件。预检失败发生在首个持久 DDL 前，因此完成修复或设置 override 后可以从头重试。旧全局 Bank Code 和 Channel Tag 在成功回填后删除。迁移还会将既有 Announcement 迁为 `ALL_CUSTOMERS`；已启用记录保持启用，并以 `COALESCE(update_time, create_time)` 回填最近发布时间，已禁用记录的发布时间保持为空。迁移不生成 Recipient，About Us 初始为空；旧 `/announcement/enabled/current` 权限会替换为 `/announcement/applicable/list`，Announcement 启用数量锁会被移除，Banner 锁保持不变。发布前必须在上述固定基线的备份或预发布数据库按同一流程验证。

## 幂等性边界

所有脚本都支持在当前版本结构上重复执行，但幂等只表示重复执行不会重复建表或重复插入默认数据：

- `01_rbac.sql` 不会升级已有表结构；
- `02_admin.sql` 不会覆盖已有管理员资料或密码，但会恢复默认记录的逻辑删除状态和默认管理员的启用状态；
- `03_framework_permissions.sql` 和 `04_rbac_permissions.sql` 不会覆盖已有权限记录；
- `05_admin_permissions.sql` 会规范化 6 项当前用户权限的公开状态并补齐有效 `admin` 角色绑定，其他已有权限字段保持不变；
- `06_i18n.sql` 会恢复国际化内置角色、菜单和默认关系，但不会覆盖已有翻译值；
- `07_rbac_admin.sql` 会补齐 `built_in` 字段、恢复 RBAC 管理内置资源与关系、收紧管理接口公开状态，但不会覆盖已有动态翻译值；
- `08_customer.sql` 会创建 Customer、客户团队成员关系、每小时活动事实及其约束，补齐默认真实客户字段和统计索引，初始化或恢复顶层 Customer `234/80666888`，恢复内置 `customer` 角色，并为所有未删除且 RBAC 身份仍有效的 Customer 幂等补齐缺失的有效角色绑定；
- `09_customer_permissions.sql` 会恢复四条 Customer 权限和当前信息角色绑定，不创建菜单；
- `10_image.sql` 会恢复图片表、内置图片管理资源及默认管理员绑定，并清理头像字段中的开发阶段绝对 URL；
- `11_customer_finance.sql` 会恢复 Reg Gift 与正常注册国家/地区 Setting，但不会覆盖已有 Setting 值或 Customer Balance Ledger；
- `12_customer_operations.sql` 会恢复 Setting、Customer 和 Team 的内置角色、权限、菜单及默认管理员绑定，但不会覆盖已有动态翻译值；
- `13_customer_deposit.sql` 至 `16_payment_banks.sql` 会恢复缺失的当前结构、Setting 和基础选项，不会写入 Payment Channel 密钥，也不会重复插入已有业务记录或 Payment Bank 路由；
- `17_customer_finance_permissions.sql` 会恢复 Finance、充值、提现、账本和推荐设置的内置权限、菜单及默认管理员绑定，但不会覆盖已有动态翻译值；
- `18_content.sql` 会恢复 Content 与 Customer Support 的当前结构、Setting、内置权限、菜单及默认管理员绑定，但不会覆盖已有动态翻译值或内容数据；
- `19_market.sql` 会恢复 Market 管理角色、权限、菜单和默认管理员绑定，但不会覆盖已有动态翻译值或删除 Market 业务数据；
- `06_i18n.sql`、`07_rbac_admin.sql`、`10_image.sql`、`12_customer_operations.sql`、`17_customer_finance_permissions.sql`、`18_content.sql` 和 `19_market.sql` 会恢复各自内置菜单的 `keep_alive` 规范值，确保只有声明的 21 个顶层分页列表页启用页面缓存；
- `20_admin_operations.sql` 会恢复小范围运营角色（包括 `statistics:viewer`）、三个指定 Admin User 及其固定授权范围，并把四个统计查看员的 `homePath` 恢复为 `/dashboard`；已有账号的密码和其他资料保持不变；
- 脚本不会删除额外的业务数据；
- 历史版本升级、字段变更和索引变更仍需专门的迁移脚本。

## 自动化测试

使用部署脚本的模块会在各自 `pom.xml` 中将所需 SQL 复制到测试 classpath：

```text
deploy/sql/<script>.sql -> sql/schema/<script>.sql
```

当前测试加载方式如下：

- `gnilc-auth-rbac` 的 `RbacSchemaIT` 验证 `01_rbac.sql`、`03_framework_permissions.sql` 和 `04_rbac_permissions.sql`，其他模块集成测试只加载 `01_rbac.sql`；
- `fission-core` 的 Schema 集成测试验证 `02_admin.sql`、`05_admin_permissions.sql` 至 `20_admin_operations.sql`，包括上一版结构补列、约束与整套脚本重复执行；共享应用集成测试按 `01` 至 `20` 顺序初始化；
- `fission-core` 的 API 测试恢复基线数据时会重新执行 `02_admin.sql` 至 `20_admin_operations.sql`，确保全库清理后框架、RBAC、Admin、Customer、Setting、Finance、国际化、图片、Content、Market 和业务角色均恢复到真实部署基线；
- `fission-bootstrap` 会复制并按 `01` 至 `20` 顺序执行部署 SQL，以验证最终应用组合和启动。

测试数据库固定为 Testcontainers 创建的 `gnilc_auth_test`，测试不会使用 H2、本机 MySQL、开发数据库或共享数据库。

```bash
# Docker-free 快速测试，不执行部署 SQL
mvn test

# 完整测试，使用 MySQL 8 和 Redis 8 Testcontainers
mvn verify
```

## 安全要求

- 不要把数据库密码写入 SQL、文档、脚本参数或提交记录；使用客户端交互式密码输入或安全的凭据管理方式。
- Admin 当前用户相关的 6 项权限默认要求 `admin` 角色；Customer 自助和 Team 接口要求 `customer` 角色；Reg Setting 与 Setting Log 要求 `setting:manager`，Customer 管理要求 `customer:manager`；后台管理员、角色、权限和菜单管理接口要求 `rbac:manager`；只有注册、登录、刷新和退出等会话端点保持公开访问。
- 不要在共享数据库或未备份的现有数据库上试运行初始化脚本。
- 自动化测试只能连接由 Testcontainers 管理的临时数据库。
- 本目录只处理 MySQL 结构和基础数据，不负责 Redis 初始化。
