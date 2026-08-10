# 07. Service 与实现

## Service 接口

`SVC-001 MUST` Service 接口按内聚资源或业务能力组织，不得成为跨领域方法集合。

`SVC-002 MUST` 公共方法名称、参数和返回类型完整表达合同。可缺失、空集合、失败和幂等行为必须可从名称或 Javadoc 判断。

`SVC-003 MUST` Service 接口不得暴露 Controller、Servlet、HTTP 响应、Redis 客户端、数据库连接或 Mapper XML 参数等基础设施对象。

`SVC-004 SHOULD` 只有存在真实替换实现、跨模块公共合同或框架代理需求时才创建接口。单一内部实现不应为了目录对称强制增加接口。

`SVC-005 MUST` 布尔返回值只用于 `false` 是正常可预期结果的查询或尝试操作。写入失败不得返回 `false` 后静默继续，应抛出可分类异常。

## Service 实现

`SVC-006 MUST` Spring Service 使用构造器注入和 `private final` 依赖。实现类只扩展其拥有实体的 MyBatis-Plus `ServiceImpl`。

`SVC-007 MUST` Service 写操作按以下顺序组织：输入规范化、参数校验、加载现有资源、业务状态校验、唯一性或关系校验、持久化、关联副作用、事件发布、返回结果。

`SVC-008 MUST` 业务校验、状态转换、事务和外部资源协调集中在拥有操作的 Service；调用方不得分别拼装同一流程。

`SVC-009 MUST` Service 优先使用 `lambdaQuery()`、`lambdaUpdate()`、`save()`、`saveBatch()`、`updateById()` 等服务级 API。只有服务 API 无法表达查询时才调用自定义 DAO。

`SVC-010 MUST` 不得直接使用继承得到的 `baseMapper` 绕过 Service 能力。自定义 DAO 作为显式 `private final` 依赖注入。

`SVC-011 MUST` 查询集合无结果时返回空集合；可能缺失的单个查询遵循 `NAM-013`；不得在相似方法中随机返回 `null`、空集合或异常。

`SVC-012 MUST` 公共写操作的事务边界放在 Service 实现方法上，不放在 Controller 或 DAO。

`SVC-013 MUST` Service 只抛出调用方可以分类的业务异常或保留原因链的内部异常，不构造 HTTP 响应。

`SVC-014 MUST` 校验辅助方法默认保持 `private`。只有被多个真实 Service 复用且职责独立时才提取为公共策略。

`SVC-015 SHOULD` 复杂方法按业务阶段提取命名明确的辅助方法，但不得把线性流程拆成大量只包装一行代码的方法。

`SVC-016 MUST` 同一写操作中用于校验、持久化和事件的数据必须来自同一规范化候选对象，遵循 `MDL-017`。

`SVC-017 MUST` Service 发布的事件表示已完成的状态变化或待提交变化，不得发布“可能成功”的模糊事件。
