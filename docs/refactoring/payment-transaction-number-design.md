# 支付交易号 · 第 15 项实施记录

状态：2026-09-11。方案已实施并验证，用户已要求本地提交，不推送；提交记录以 Git 历史为准。

## 问题与决定

原 `utils.IdUtils` 只生成和检查 Payment Transaction Number，却以任意 ID 工具的名称放在应用公共目录。按标准 10、18，将其迁至 `payment.PaymentTransactionNumbers`，保留一个静态类共同拥有生成与格式规则。

调用从 `IdUtils.generateTransactionNo()` 改为 `PaymentTransactionNumbers.generate()`；从 `IdUtils.isValidTransactionNo(value)` 改为 `PaymentTransactionNumbers.isValidFormat(value)`。交易号仍使用 String，不增加值对象、Bean、接口或兼容别名。

## 保持的契约

- 编号仍为 PT 前缀、17 位 UTC 时间、6 位随机数字，共 25 位。
- 格式校验仍检查空值、长度、前缀、数字组成和严格日期解析；原返回与异常行为保持。
- 格式通过不代表交易存在、客户归属正确或回调可信；查询、归属检查和验签由原流程继续负责。
- 数据库唯一约束、Deposit 原有碰撞重试、Withdrawal 原有保存与失败处理保持。生成方法只产生候选编号，不独立承诺无碰撞。
- 数据库列名、JSON 字段、HTTP 路径、权限和历史交易号不变。

## 实际迁移与验收

5 个生产调用类共 2 处生成、7 处格式校验同步迁移：DepositService、WithdrawalTransferService、ProviderCallbackRouteResolver、PaymentSubTransactionApplication、ProviderCallbackLogServiceImpl。此前讨论的“6 个调用类”包含工具自身，实际调用者为 5 个。

[实现](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/PaymentTransactionNumbers.java) 与 [现有测试](../../apps/server/fission-core/src/test/java/com/gnilc/fission/payment/PaymentTransactionNumbersTest.java) 一起迁入 Payment，删除旧类和旧测试路径。收益是规则归属与调用含义清晰；原有集中实现继续保留，不以移动文件宣称流程复杂度下降。

现有两项测试直接调用真实实现，覆盖生成格式及错误日期、前缀、长度和空值拒绝；本轮仅迁移名称，不增加重复测试。这是格式行为的回归证据，不证明数据库唯一性或支付业务全链。本轮是纯命名与归属重构，不主张 bug 修复，不需要红灯证明。

验证完成：聚焦命令 `mvn -f apps/server/pom.xml -pl fission-core -am -Dtest=PaymentTransactionNumbersTest -Dsurefire.failIfNoSpecifiedTests=false test` 两项通过；所属测试入口 `pnpm test:server` 全部 821 项通过（其中 fission-core 637 项），无失败、错误或跳过，同时完成生产及测试源码编译。文档格式检查、`git diff --check` 和旧运行时引用清理检查通过。生成与校验方法体逐项对比 Git 基线，仅名称改变。

本轮未改变基础设施或前端契约，没有运行 Docker 集成验证或浏览器测试；不将单元测试结果表述为这些链路的验证。
