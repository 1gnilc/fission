# 16. 测试与完成标准

## 测试分层

`TST-001 MUST` 测试放在所属模块的 `src/test`，包结构镜像生产代码。不得创建额外 `src/intg-test` source set。

`TST-002 MUST` 纯业务分支、参数组合、状态转换和异常使用 JUnit 5、Mockito、AssertJ 的 `*Test`，不启动 Spring。

`TST-003 MUST` Controller 路由、参数绑定、JSON、统一异常和 HTTP 状态使用 `*ControllerTest`，优先选择 `@WebMvcTest`。

`TST-004 MUST` Mapper、XML SQL、逻辑删除、唯一约束、枚举、自动填充和分页使用生产同系列数据库的 `*MapperIT`。MySQL 生产项目不得使用 H2 替代。

`TST-005 MUST` Redis 数据、TTL、缓存失效、Lua、锁和消息传输使用真实目标版本 Redis 的 `*CacheIT`，不得只用 Mock 证明缓存行为。

`TST-006 MUST` 核心 API 合同使用随机端口 `*ApiIT`，覆盖真实 Controller、Service、数据库及必要缓存，但不把所有 CRUD 都提升为端到端测试。

`TST-007 MUST` 选择能验证目标行为的最轻测试层级。不得默认把所有测试写成 `@SpringBootTest`。

## 数据和隔离

`TST-008 MUST` 数据库和缓存集成测试使用 Testcontainers 或等价独占环境，不连接本机开发服务、共享测试服务或生产服务。

`TST-009 MUST` 随机端口 API 测试显式恢复数据库、缓存和客户端全局状态，不能依赖测试方法事务回滚服务端线程产生的数据。

`TST-010 MUST` 测试不依赖执行顺序、固定机器时区、真实当前时间、随机未固定数据或其他测试留下的状态。

## 覆盖要求

`TST-011 MUST` 写操作测试至少覆盖：有效输入、空值、纯空白、边界长度、超长、资源不存在、非法状态、唯一冲突和无写入副作用。

`TST-012 MUST` 完整更新测试 `null` 清空语义；部分更新测试未出现字段保持语义；关系替换测试增加、删除、重复、空集合和不存在 ID。

`TST-013 MUST` 事务测试覆盖提交和回滚，并验证提交前不发生 `AFTER_COMMIT` 副作用。

`TST-014 MUST` 国际化错误测试至少覆盖默认语言、一个非默认语言、缺失消息和参数化消息。

`TST-015 MUST` 时间测试显式设置时区并验证 UTC JSON、数据库精度和日历值不被错误转换。

`TST-016 MUST` 测试名称描述可观察行为和条件，例如 `createResourceRejectsWhitespaceOnlyName`，不使用 `testCreate1`。

## 完成标准

`TST-017 MUST` 完成前运行所属模块的格式化、静态分析、编译和风险相称的测试。不得通过关闭规则、忽略失败或扩大类型逃逸使检查通过。

`TST-018 MUST` 删除或重命名后搜索旧名称，确认源码、测试、配置、SQL、消息资源和文档不存在陈旧引用。

`TST-019 MUST` 最终 Diff 只包含需求相关代码，没有临时产物、生成噪声、无关重构和意外配置变化。

`TST-020 MUST` 无法执行的检查必须在交付说明中明确列出原因和剩余风险，不得声称已经验证。
