# Agent 指令整合、`.coding` 退役与 Test Value Gate 规格

状态：已接受（GitHub Issue #57）

基线：`main` @ `ec6156dd58bc95a1221231270b4c68e3c4c4646a`

工作分支：`codex/test-value-gate-spec`

工作树：`/Volumes/fc/fission/test-value-gate-spec`

替代：原 `docs/test/test-value-gate-spec.md` 草案

## 1. 结论与目标状态

本规格合并两项工作：

1. 保留 `.coding` 中经当前代码、已接受架构或已观察缺陷证明仍有价值的少量规则；
2. 完整保留 Test Value Gate、Mock 证据边界、Buggy-State Replay、Targeted Mutation 和 Controller Transport Evidence 的改进目标。

目标不是继续修补 `.coding`，而是取消它的强制规范身份。有效规则迁移到真正拥有它们的位置后，删除 `.coding/backend` 与 `.coding/frontend`，不保留并行、只读或归档版本。

最终 Agent 指令架构为：

```text
AGENTS.md
  -> 稳定、仓库级、跨模块的执行规则

apps/<module>/AGENTS.md
  -> 模块特有边界、框架约束和验证命令

CONTEXT.md
  -> 领域词汇和概念关系

docs/adr/
  -> 持久、代价高、需要解释原因的架构决定

docs/test/test-strategy.md
  -> Server 测试后缀、Maven lane、位置和基础设施隔离事实

docs/test/testing-guide.md
  -> Test Value Gate 的 Server 解释、测试层选择和证据操作

TypeScript / ESLint / Stylelint / Maven / 测试 / CI
  -> 能够机器验证的语法、类型、格式和运行约束
```

`.coding` 不再作为第五套权威来源存在。

## 2. 问题陈述

### 2.1 `.coding` 没有稳定的责任边界

`.coding/backend` 自称不是业务需求或架构设计，但其规则实际规定：

- 所有管理资源采用固定 Controller、Service、ServiceImpl、Dao、Bo、Dto、Vo 七层结构；
- Service 暴露 MyBatis-Plus `IService<BO>`；
- 持久化模型默认拥有 `Long id`、`del`、`createTime` 和 `updateTime`；
- 写操作发布事件，关系替换发布 `Action.REPLACE`；
- 权限事件如何映射缓存清理；
- Controller 全部使用 POST；
- 测试必须采用哪些层级、Mock 和断言组合。

这些内容包含架构、领域生命周期、协议和测试策略，不只是编码风格。

`.coding/frontend` 同样把一种 Admin 资源页实现提升为 246 条 `MUST`，包括固定表单打开顺序、提交顺序、未保存保护、错误重试、状态切换和测试矩阵。这些行为有时是正确需求，有时并不存在，不能由通用编码规范自动创造。

### 2.2 它不是机器可执行的标准

Codex、Claude、编译器、Lint 和 CI 不会因为目录名为 `.coding` 自动读取它。当前只有：

- [`apps/server/AGENTS.md`](../../apps/server/AGENTS.md) 间接要求读取 `.coding/backend`；
- [`apps/admin/AGENTS.md`](../../apps/admin/AGENTS.md) 间接要求读取 `.coding/frontend`。

Mobile 和共享 packages 不读取 `.coding/frontend`。全仓库也没有脚本、构建或 CI job 消费 `.coding` 规则编号。

结果是：遵循链接的 Agent 承担完整提示成本，未进入该指令链的 Agent 完全不受约束。

### 2.3 规则规模压过有效决策

当前 `.coding` 共 48 个文件、3,868 行、约 171 KB：

- Backend：3 个文件、1,328 行、31 条规则；
- Frontend：45 个文件、2,540 行、292 条规则，其中 246 条为 `MUST`；
- Frontend 另有 85 个 checklist 项、案例、参考矩阵和模板。

全仓库全部 `AGENTS.md` 合计仅 244 行、约 24 KB。大量 `.coding` 内容与根 `AGENTS.md` 的最小实现、单一事实来源、类型、错误处理、模块边界、可访问性和完成标准重复，却拥有更具体、更容易机械执行的清单。

### 2.4 它产生例外和同步债务

仓库已经为合法模型显式记录多个对 `.coding` 的覆盖：

- [`ADR-0028`](../adr/0028-model-append-only-audit-rows-without-update-or-delete-fields.md) 的 append-only 行；
- [`ADR-0030`](../adr/0030-model-content-owned-value-rows-without-independent-lifecycle-fields.md) 的聚合内部值行；
- [`ADR-0034`](../adr/0034-separate-payment-bank-identity-from-provider-routing-codes.md) 的 Provider Bank Code；
- Server 现有 HTTP method 和 Provider Callback 的 GET/POST 例外；
- Admin 对上游代码与 BEM 适用范围的例外。

Issue #22 还必须单独声明不创建 Variant Service/ServiceImpl、不添加无业务意义的生命周期字段，并豁免 Mapper-call `verify` 型 ServiceTest。

正确顺序应是需求和领域模型决定代码形态，而不是先服从通用形状，再为自然差异编写例外。

### 2.5 它没有阻止规则明确反对的问题

`.coding/frontend` 已要求测试用户可观察行为并禁止 Mock 被测逻辑，但规范引入后仍出现：

- [`finance-drawer-contracts.test.ts`](../../apps/admin/src/views/finance/__tests__/finance-drawer-contracts.test.ts) 读取源码字符串证明 Drawer、组件和 CSS 行为；
- [`dashboard/index.test.ts`](../../apps/admin/src/views/dashboard/__tests__/index.test.ts) 匹配精确 directive 源码证明权限；
- [`market/category/form-workflow.test.ts`](../../apps/admin/src/views/market/category/__tests__/form-workflow.test.ts) 声称证明小写 Code 不转换，却只断言一个可选字段的 parser 为 `undefined`，删除整个字段仍可通过；
- `.coding/frontend` 自己的 workflow test 模板声称证明失败后输入仍可编辑，却没有操作或断言真实输入。

这说明增加正确文字不等于建立了有效门禁。

### 2.6 初始设计没有经过行为评测

2026-08-09 的 PR #23 一次加入 116 个 `.coding` 文件、5,536 行，只验证类型检查和提交规则，没有固定任务下的 Agent A/B、返工率、缺陷捕获率或 mutation 评测。

次日修改一个 DTO 命名选择便需要同步 18 个规范、模板和案例文件。再下一天，PR #25 删除 67 个 Backend 文件、净减 1,649 行，并明确称初版包含 unsupported、duplicated、template、checklist 和 reference 内容。

Frontend 的 45 个文件自引入后没有更新，而 Admin 已经历多轮大型实现。这不能证明规则从未被阅读，但证明没有形成可见的反馈演进机制。

## 3. 目标

1. 删除 `.coding` 这套重复、非自动发现、非机器执行的权威来源。
2. 只保留有当前证据、稳定 owner 且不与现有规则重复的内容。
3. 不把 `.coding` 的规则编号、模板、案例或 checklist 搬到新目录。
4. 将跨模块测试价值规则统一为根 Test Evidence Gate。
5. 收敛 Server 测试文档职责：test strategy 只拥有技术 lane/隔离，精简 testing guide 只拥有价值选择和证据操作。
6. 将领域和架构决定放回 Context 或 ADR，不再表达为通用编码形状。
7. 将能够由现有工具验证的规则交给现有工具，不再用重复 prose 强化。
8. 保持现有生产行为、HTTP 合同、数据库 schema 和测试代码不变。
9. 降低 Agent 每次开始任务时必须读取和合并的规则体积。
10. 使后续每条新增规则都能说明当前证据、owner 和失败信号。

## 4. 非目标

- 不批量修改生产代码以符合或摆脱 `.coding` 的历史规则。
- 不批量删除、重命名或修复现有低价值测试。
- 不改变任何业务行为、用户流程、权限、事务或缓存行为。
- 不修改 GPT 模型、reasoning effort 或 Codex 全局配置。
- 不新增另一套 portable coding standard。
- 不创建 `.coding` 的 archive、legacy 或只读镜像。
- 不复制冻结的 RBAC、Vben 或中性模板代码到其他文档。
- 不新增细粒度 `AGENTS.md` 或 `CONTEXT.md`。
- 不引入 PIT、Stryker、ArchUnit 或自定义 ESLint 插件；需要新机器检查时另立有证据的范围。
- 不要求每项功能同时具有 Unit、Controller、Mapper、Integration 和 API 测试。
- 不新增覆盖率、测试数量、Mock 数量或测试/生产行数阈值。
- 不把所有 Mock 判定为错误。

## 5. 保留规则的准入门

`.coding` 中的规则只有同时满足以下条件才迁移：

1. **Current Evidence**：当前代码、已接受 ADR、明确需求或已观察缺陷证明该规则仍需要；
2. **Unique Value**：根或模块 `AGENTS.md`、Context、ADR、编译器、Lint、测试和 CI 尚未完整覆盖；
3. **Stable Owner**：能够确定唯一责任 owner，不需要在多个文件复制；
4. **Behavioral Signal**：能够说明违反后会产生什么实际错误，而不只是“写法不同”；
5. **Proportional Scope**：规则只约束当前需要的边界，不把一种实现形状推广到所有模块；
6. **No Frozen Example Dependency**：理解规则不依赖复制某个历史实现；
7. **Maintenance Test**：以后出现第二个合法例外时，优先重新审查规则范围，而不是继续积累例外。

不能通过该门的内容直接删除，不迁移为“可选建议”。

## 6. 有价值内容的迁移映射

### 6.1 已被根 `AGENTS.md` 覆盖，不再迁移

| `.coding` 中的有效语义 | 当前权威内容 | 处理 |
| --- | --- | --- |
| 只实现已确认需求 | Root Minimal Implementation / Evidence-Gated Scope | 删除重复规则 |
| 不为未来场景加抽象 | Root Minimal Implementation | 删除重复规则 |
| 一个概念一个事实来源 | Root Single Source Of Truth | 删除重复规则 |
| 类型边界一次建模，避免 `any` 和双重断言 | Root TypeScript And Vue | 删除重复规则 |
| 页面和 Controller 保持薄 | Root Module Boundaries | Server 增加极窄的 BO/DAO transport 约束，其余删除 |
| 使用框架生命周期和公共能力 | Root TypeScript And Vue / Control Flow | Admin 补充真实 Vben adapter owner，其余删除 |
| 临时状态使用 `finally` 恢复 | Root Control Flow And Errors | 删除重复规则 |
| 不吞异常或默认成功 | Root Control Flow And Errors | 删除重复规则 |
| i18n、可访问名称和键盘行为 | Root TypeScript And Vue | 删除重复规则 |
| BEM | Root 已有项目所有权和改动范围定义 | 删除 `.coding` 的全 Admin BEM 规则与例外 |
| 完成前清理旧实现和临时代码 | Root Replacement And Cleanup / Completion | 删除重复规则 |

### 6.2 迁移到根 `AGENTS.md`

根规则只新增一个紧凑的 `Test Evidence` 章节，作为仓库级唯一 Test Value Gate。它适用于 Server、Admin、Mobile 和 packages，解决 `.coding/frontend` 未覆盖 Mobile/packages 的问题。

该章节包含：

- Test Value Gate 四问；
- 不按生产类或方法一对一创建测试；
- 不得 Mock 测试声称验证的行为、校验、错误分类或返回结果；
- Mock Collaborator 时，只能证明真实 Subject 对该事实或故障的响应；
- Bug fix 测试必须提供 Buggy-State Replay 或 Targeted Mutation 的 FAIL -> PASS 证据；
- Mock 下游异常只算调用者的错误处理或 Transport Evidence；
- 没有正确测试 seam 时记录限制，不制造自证测试；
- 测试数量、覆盖率和“全绿”不是完成证据。

另保留一条跨模块敏感信息边界：密码、凭证、Session Token、签名、原始内部异常和被拒绝的敏感输入不得进入 URL、用户响应、普通日志或非必要持久状态。可选 Password/Secret 更新字段只在用户本次明确输入时提交，不自动 trim、回显或从前端缓存复用旧值。

根 `AGENTS.md` 不新增规则编号、模板或完整示例，新增内容保持紧凑。Frontend 标准中其他有价值但只适用于 Admin 的数据建模和列表身份规则保持原作用域，不提升为仓库级要求。

### 6.3 迁移到 `apps/server/AGENTS.md`

移除 `.coding/backend` 强制链接后，只保留以下 Server 特有、当前仍有效且根规则没有完整表达的约束：

1. Controller 只拥有 transport 参数和响应，不导入 DAO，不接收或返回 BO；
2. 完整更新需要把可空 BO 字段清为 `null` 时，使用 MyBatis-Plus `FieldStrategy.ALWAYS`，不依赖默认非空更新策略；
3. 同时进入数据库和 JSON 的枚举使用同一个显式稳定协议值与显式解析，不依赖 Java enum constant 名；
4. 将现有“新 Handler 默认 POST 并使用 JSON Request DTO”直接写成 Server 本地规则，不再表述为“backend standard 的 POST shape”；既有 Handler 和 Provider Callback 继续服从当前 HTTP 合同与 ADR-0024；
5. 将现有 HTTP DTO/VO 使用 Lombok `@Data` 的项目选择直接写成 Server 本地规则，不再反向引用 backend standard；内部 immutable carrier 继续按现有 `@Value` 规则处理。

这些内容合计保持简短，不恢复七层资源模板、`IService<BO>`、Service 级 ORM、统一逻辑删除或通用事件要求。

### 6.4 迁移到 `apps/admin/AGENTS.md`

移除 `.coding/frontend` 强制链接与对 `NAM-019`/`STY-001` 的例外引用。保留现有 Admin 领域、API 边界和验证命令，并增加以下少量当前规则：

1. 优先复用项目现有 `#/adapter/form`、共享 request client、`useVbenDrawer`、`useVbenForm`、`useVbenVxeGrid`、`VbenTableAction` 和相邻项目代码；不从通用模板翻译或重建第二套请求、表单、Drawer、Grid 生命周期；
2. ID、金额、Instant、时区和精度敏感值按 API/ADR 的传输合同建模，只在展示边界格式化；
3. 会增删或重排的列表、树和表格使用稳定、唯一、不可变的业务身份作为 key，不用数组索引或展示路径代替；
4. 认证、语言选择和通用请求错误的解析由共享 request client/application boundary 拥有，页面不得再次显示同一失败；
5. 保存失败不得显示成功、发出 `success`、按成功刷新或关闭可编辑容器；当前流程允许重试时保留输入；
6. 未保存保护、失败重试、额外 loading/empty/error 状态只在当前需求或既有用户合同需要时实现，不由资源页模板自动产生。

其余类型、错误、i18n、可访问性、BEM 和完成规则继承根 `AGENTS.md`，不在 Admin 文件重复。

### 6.5 保留在现有 Context 与 ADR

| 有价值规则 | 唯一 owner | 实施处理 |
| --- | --- | --- |
| Client Business String 原样校验与持久化 | `apps/server/CONTEXT.md` + ADR-0022 | 删除 ADR 中对 `SVC-002` 的反向引用；不复制规则 |
| Append-only 行没有 update/delete 字段 | ADR-0028 | 删除“对 MOD-001 的例外”措辞，直接陈述正向决定 |
| 聚合内部值行没有独立生命周期字段 | ADR-0030 | 删除“对 MOD-001 的例外”措辞，直接陈述正向决定 |
| Provider Bank Code 没有通用逻辑删除 | ADR-0034 | 删除“对 MOD-001 的例外”措辞，直接陈述正向决定 |
| Provider Callback GET/POST | ADR-0024 + Server AGENTS | 保留，不再描述为 portable rule 例外 |
| Admin UI 权限不是 Server 授权 | Admin Context/AGENTS + ADR-0008 | 保留，不复制 Frontend `SEC` 规则 |
| 内置 RBAC Resource 保护 | ADR-0009 | 保留现有决定，不迁移 `.coding` 删除配方 |
| Admin Query Cache 事务内和提交后失效 | ADR-0012 | 保留现有决定，不扩大为通用事件规则 |
| 前端安全 ID 与分页数字 | ADR-0002 | Admin 按传输合同建模，不复制具体格式 |
| Instant 与时区转换 | ADR-0004 | Admin 按传输合同建模，展示边界转换 |
| 金额存储精度 | ADR-0036 | Admin 保留字符串/精度语义，不在 Agent 规则复制位数 |
| 请求错误本地化边界 | ADR-0018 | Admin 复用共享 request/application boundary，不复制错误类型表 |

### 6.6 RBAC 实现细节不迁移为新全局规则

`.coding/backend` 中的 RBAC Event、Permission Cache Reset、自动配置类名和 Handler 形状已有当前代码及 focused/integration tests。它们不是全 Server 通则，本次不创建新 ADR 来原样接收这些实现细节。

已有 ADR-0012 继续拥有 Fission Admin Query Cache 的事务内和提交后失效决定；它不被扩大解释为所有 Permission Cache 的通用架构。若未来确有独立、代价高且需长期稳定的 RBAC Cache 决策，再由单独需求创建 ADR。

### 6.7 迁移到精简 Server Testing Guide

将 `.coding` 中仍有价值的测试证据语义与原 Test Value Gate spec 合并到精简 [`docs/test/testing-guide.md`](../test/testing-guide.md)。现有 [`docs/test/test-strategy.md`](../test/test-strategy.md) 继续唯一拥有后缀、Maven lane、测试位置和基础设施隔离事实；testing guide 引用这些事实，不复制：

- Controller、Service、Mapper、Cache、Integration、ApiIT 的证据边界；
- Test Value Gate 的 Server 解释和 Mock 正反例；
- Buggy-State Replay / Targeted Mutation 操作方法；
- HTTP status 与 `R.code` 分开断言；
- 目标命令和 Definition of Done；
- Testcontainers、RANDOM_PORT、事务和 Redis 清理只在需要解释如何选用时引用 `test-strategy.md`，不重写其完整规则。

精简后的 testing guide 不超过 300 行，不保留：

- 固定测试比例；
- 每层必须有测试；
- 每个服务固定 ApiIT 数量；
- 大段通用测试基础设施示例实现；
- 与当前仓库不一致的 `ContainersTestSupport` 等模板；
- 重复的最小交付清单；
- 外部项目案例清单；
- Postman/Newman 等当前未采用流程。

### 6.8 由现有工具负责，不迁移为 prose

以下规则已有编译器、Formatter、Lint、Stylelint 或测试能力，应继续由现有配置执行：

- TypeScript strict 类型错误；
- import 和格式顺序；
- Vue/TypeScript 编译错误；
- CSS 格式和现有 Stylelint 规则；
- 未使用导入、明显不可达代码和现有 Lint 规则；
- Maven 测试 lane 和测试报告；
- 生产构建是否成功。

本次不新增工具规则；只删除重复 prose。未来若发现现有工具没有覆盖一个当前缺陷，再单独增加最小机器检查。

## 7. 明确删除、不迁移的 `.coding` 内容

以下内容没有稳定的全局适用性，或已经证明会制造额外范围：

- Controller/Service/ServiceImpl/Dao/Bo/Dto/Vo 七层资源骨架；
- Service 必须扩展 `IService<BO>`、实现必须扩展 `ServiceImpl`；
- 单表行为必须使用 Service 级 MyBatis-Plus API；
- 所有 BO 默认具有 `Long id/del/createTime/updateTime`；
- 创建和完整更新必须共用一个 DTO；
- 任意写操作必须发布事件；
- 任意关系替换必须使用固定差集算法和 `Action.REPLACE`；
- 任意 Controller 修改触发整类 Handler 的 POST/DTO 重构；
- 固定依赖变量名、固定方法名和固定包结构；
- 固定表单打开与提交步骤；
- 所有可变表单默认获得未保存保护和失败重试；
- 每个资源固定的 Unit/Controller/Mapper/Cache/Api 测试矩阵；
- 固定 CRUD ApiIT 和四类资源校验测试；
- Frontend 四张 checklist、七张 reference matrix、虚构框架模板；
- Backend 797 行冻结 RBAC 代码案例；
- 与实际 Vben API 不一致的 `@/ui`、`useDrawer`、`useForm`、`TableActions` 等模板角色；
- 规则编号、Changelog 和 portable migration 说明。

这些内容不得迁移到新目录或以“推荐实践”继续存在。

## 8. Test Value Gate 详细要求

### 8.1 四个准入问题

新增、修改或在交付说明中作为证据引用每个测试前，必须能够回答：

1. **Contract**：保护哪个调用者可观察行为、不变量、失败模式、协议或基础设施语义？
2. **Failure**：什么真实回归能够让它失败，同时生产代码仍可编译或应用仍可启动？
3. **Evidence**：为什么这是证明该事实所需的最轻测试层？
4. **Authority**：该事实是否已经被另一个更权威的测试证明？

答案不要求写成测试注释或 Test ID。测试名称、Arrange/Act/Assert 和所属层应表达其证据；发生 bug fix、存在重复层或证据不直观时，在 Issue、PR 或交付说明中记录。

### 8.2 不通过 Value Gate 的测试

以下情况不得单独授权测试存在：

- 生产类、字段、getter、setter、constructor、enum 或常量只是存在；
- Mock 所有协作者后逐行 `verify` 当前实现调用顺序；
- 被测方法是没有策略、分支、状态或失败处理的透传；
- 读取源码文本或反射注解来证明可以由运行时测试更可靠证明的事实；
- 同一事实已在相同或更高置信度的权威层被证明；
- 无法指出代码仍能编译时测试应捕获的真实回归；
- 只为满足覆盖率、测试数量、测试比例或逐层清单。

较低层测试只有在增加穷举分支、确定性故障注入、并发语义或精确失败定位等不同证据时才与较高层测试共存。

### 8.3 Mock 证据边界

- Subject Under Test 必须是真实实例、真实函数或真实组件；
- 不得 Mock、Spy 替换或 Stub 掉测试声称验证的对象、校验、错误分类或返回结果；
- Mock 可以构造 Subject 边界之外的 Collaborator 事实，例如数据库返回记录已存在、Provider 返回 503、消息发布失败或固定时间；
- Subject 必须真实消费该事实并产生被断言的结果；
- Collaborator mock 抛异常时，测试只能证明 Subject 的传播、转换、清理、回滚或后续调用停止；
- Collaborator mock 返回业务对象时，测试只能证明 Subject 的绑定、转换、序列化或编排；
- `verify` 只用于可观察副作用、协议交互或负向边界，不复制完整生产调用序列。

### 8.4 Bug 修复的红灯证明

用于证明 bug fix 的新增或修改测试，必须用同一个目标命令提供：

```text
Buggy 状态或 Targeted Mutation -> FAIL
候选修复状态                    -> PASS
```

优先使用 Buggy-State Replay：

1. 临时 worktree 检出修复前 commit；
2. 只应用测试差异；
3. 运行最小目标测试；
4. 确认因用户报告的症状失败，而不是编译、fixture 或环境错误；
5. 在候选修复上运行同一命令并确认通过。

以下情况使用 Targeted Mutation：

- 新功能在旧 commit 不存在；
- 测试不能独立应用或旧状态不能编译；
- 删除或反转新增 guard、分支、映射或状态转换能形成最小错误实现。

Mutation 只改变当前 Contract 直接相关的一个变量，并在临时 worktree 执行。完成后删除临时 worktree，不把 mutant、调试代码或生成产物带入交付。

Red Proof 记录至少包含 buggy commit 或 mutation 描述、实际执行命令、失败测试及失败摘要，以及候选状态下相同命令的通过摘要。

结果解释：

| Buggy/Mutant | Candidate | 证据分类                             |
| ------------ | --------- | ------------------------------------ |
| FAIL         | PASS      | 能区分本次缺陷，可作为修复证据       |
| PASS         | PASS      | 只能算既有回归证据，不能证明本次修复 |
| FAIL         | FAIL      | 测试、环境或修复仍有问题             |
| PASS         | FAIL      | 测试方向或候选行为可能错误           |

文档、格式、纯重命名和没有声称修复缺陷的测试不要求 Red Proof，但新增测试仍必须通过 Value Gate。

如果没有能够触达真实缺陷的正确 seam，应记录该限制，不得用较浅的 mock 自证测试替代红灯证明。

### 8.5 Controller Mock 异常只算 Transport Evidence

ControllerTest 使用 mock Service 抛异常时，只能证明：

- Controller 调用了正确业务入口；
- 异常被当前 Controller/Advice 映射为正确 status、content type、`R.code` 和 JSON envelope；
- Controller 自己拥有的绑定、转换或响应逻辑正确。

这类测试不得命名或报告为“非法业务输入被拒绝”“Service 校验已覆盖”或“真实失败路径已验证”。

如果非法输入由 Service 规则拥有，必须由以下一种权威证据证明：

- 真实执行该 Service 的 focused test；或
- 经过真实 Service 的 Integration/ApiIT。

两者不默认同时要求。只有较低层提供穷举分支或精确诊断，而较高层提供跨层协作时才同时保留。

通用异常 envelope 已由 `RestExceptionControllerAdviceControllerTest` 等 owner 证明时，不在每个 Controller 重复相同 mock 异常。一个测试同时包含 malformed JSON 和 mock business exception 时，应拆分或明确两个 Contract。

### 8.6 Server 测试证据路由

| 要证明的事实 | 首选权威层 | Mock 边界 |
| --- | --- | --- |
| 纯业务校验、计算、状态转换、失败顺序 | 真实 Service/领域对象的 `*Test` | Mapper、Provider、时钟、消息等外围 Collaborator |
| 路由、绑定、JSON、status、content type、异常 envelope | `*ControllerTest` | Service 可 mock，但证据仅限 transport |
| Mapper SQL、索引、约束、分页、逻辑删除 | MySQL `*MapperIT` | 不用 mock 数据库证明 SQL |
| Redis value、TTL、原子操作、Pub/Sub、锁 | Redis `*CacheIT` | 不用 mock Redis 证明 Redis 语义 |
| Spring 事务、事件、AOP 或多个真实组件协作 | focused `*IT` | 只 mock 被测协作之外的外部边界 |
| 关键公开 HTTP 流程、鉴权、线程边界和持久化结果 | 少量 `*ApiIT` | 保持业务链真实；外部 Provider 可用协议等价 fake/mock |

该表只在 Value Gate 已确认存在独特证据需求后使用。

## 9. Test Value Gate 示例

### 9.1 禁止：Mock 制造业务结论

```java
doThrow(new InvalidArgumentException("Classification is required."))
        .when(customerService).updateRealCustomer(any());

mockMvc.perform(post("/customer/real-customer/update")
                .contentType(APPLICATION_JSON)
                .content("{\"customerId\":7}"))
        .andExpect(jsonPath("$.error")
                .value("Classification is required."));
```

若测试声称证明“缺少 Classification 会被业务拒绝”，异常由 mock 提供，与输入没有因果关系，因此不通过 Value Gate。

### 9.2 允许：Controller 只证明 Transport Evidence

相同 mock 只有在测试名称和交付说明明确限定为以下事实时才允许：

```text
serviceInvalidArgumentUsesTheBusinessErrorEnvelope
```

如果统一 Advice 已有相同证据，则根据 Authority 问题删除这个 Controller 重复测试。

### 9.3 允许：真实 Service 产生业务错误

```java
CustomerRealCustomerDto command = new CustomerRealCustomerDto();
command.setCustomerId(7L);

assertThatThrownBy(() -> customers.updateRealCustomer(command))
        .isInstanceOf(InvalidArgumentException.class)
        .hasMessage("Classification is required.");

verifyNoInteractions(customerContextService);
```

真实 `CustomerServiceImpl` 拥有校验，Mock 没有制造预期异常。

### 9.4 允许：Mock 提供外围事实

```java
when(userMapper.selectCount(any())).thenReturn(1L);

assertThatThrownBy(() -> users.create(command))
        .isInstanceOf(DuplicateEmailException.class);

verify(userMapper, never()).insert(any());
```

Mock 只提供“邮箱已存在”的数据库事实；真实 Subject 产生异常并停止写入。

### 9.5 Red Proof 交付记录

```text
Contract: 缺少 realCustomer 时必须在读取 Customer 前失败
Mutation: 删除 CustomerServiceImpl 中 realCustomer != null guard
Command: mvn -f apps/server/pom.xml -pl fission-core -am \
  -Dtest=CustomerServiceImplTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
Mutant: FAIL - expected InvalidArgumentException but none was thrown
Candidate: PASS
```

只报告“`mvn test` 通过”不满足 bug-fix 证据要求。

## 10. 文件级实施范围

### 10.1 修改

```text
AGENTS.md
apps/admin/AGENTS.md
apps/server/AGENTS.md
.github/pull_request_template.md
docs/agents/instruction-files.md
docs/test/testing-guide.md
docs/adr/0022-validate-client-business-strings-without-normalization.md
docs/adr/0028-model-append-only-audit-rows-without-update-or-delete-fields.md
docs/adr/0030-model-content-owned-value-rows-without-independent-lifecycle-fields.md
docs/adr/0034-separate-payment-bank-identity-from-provider-routing-codes.md
```

### 10.2 新增

```text
docs/agents/guidance-consolidation-spec.md
```

### 10.3 删除

```text
.coding/backend/**
.coding/frontend/**
```

原未跟踪的 `docs/test/test-value-gate-spec.md` 草案已在生成本规格时被替代，不是确认后的实施项，也不作为并行实现来源。`docs/test/test-strategy.md` 继续保留其独立技术职责。

### 10.4 不修改

```text
apps/**/src/main/**
apps/**/src/test/**
packages/**
internal/**
pom.xml
package.json
pnpm-lock.yaml
.github/workflows/**
Codex 全局配置
```

`docs/agents/instruction-files.md` 只补充当前仓库不再采用独立 portable instruction bundle：稳定执行规则进入 `AGENTS.md`，链接指南只承载有明确主题 owner 的操作细节。它不复制本规格的 Test Value Gate 或模块规则。

## 11. PR Template 改进

将当前宽泛的“是否存在适当 unit/controller/mapper/cache/integration/API coverage”改为证据输入：

```text
## Test evidence

- Contract protected:
- Authoritative test and command:
- Red proof for bug fixes: buggy commit or mutation -> FAIL; candidate -> PASS
- If no test was added, why existing evidence is sufficient:
```

文档、配置或非修复变更可以填写“不适用”。不得为了填写模板新增测试。

## 12. 迁移与删除顺序

1. 在根 `AGENTS.md` 添加紧凑 Test Evidence Gate。
2. 将 Server 独有的少量稳定规则迁入 `apps/server/AGENTS.md`，并展开其中两处对 backend standard 的间接引用。
3. 将 Admin 的真实 Vben/request owner、传输精度、稳定列表身份和 evidence-gated UI 状态规则迁入 `apps/admin/AGENTS.md`。
4. 精简 testing guide，并让 `test-strategy.md` 继续唯一拥有 Maven lane、位置和基础设施隔离事实。
5. 将 ADR-0022/0028/0030/0034 改成不依赖 `.coding` 的正向决定。
6. 更新 PR template。
7. 删除 Admin/Server AGENTS 对 `.coding` 的链接、规则编号和“backend standard shape”等间接引用，并更新 instruction-files 指南。
8. 删除 `.coding/backend` 与 `.coding/frontend`。
9. 搜索所有陈旧路径、规则编号和例外措辞。
10. 检查最终差异只包含第 10 节列出的文档。

删除顺序必须遵循“先迁移唯一价值，再删除旧来源”，避免短暂丢失有效约束。最终状态不得同时保留新旧规则。

## 13. 验收标准

### 13.1 `.coding` 完全退役

以下路径不存在：

```text
.coding/backend
.coding/frontend
```

```bash
test ! -e .coding
```

必须恰好删除当前 48 个 tracked `.coding` 文件：

```bash
test "$(git diff HEAD --name-only --diff-filter=D -- .coding | wc -l | tr -d ' ')" = 48
```

以下搜索无结果：

```bash
rg -n '\.coding(?:/|\b)|Backend Coding Standard|Frontend Coding Standard|portable coding standard|backend standard|frontend standard|test-value-gate-spec\.md|\b(MOD|SVC|STR|PER|REL|EVT|CFG|GOV|ENG|BND|NAM|COD|TYP|CON|FUN|STA|API|FRM|VAL|ERR|ASY|PAG|GRD|DRW|CMP|SEC|I18N|A11Y|STY|TST)-[0-9]{3}\b' \
  AGENTS.md apps docs .github README.md README.zh-CN.md \
  --glob '!docs/agents/guidance-consolidation-spec.md'
```

### 13.2 Test Value Gate

- 根 `AGENTS.md` 存在唯一仓库级 Test Evidence Gate；
- 包含 Contract、Failure、Evidence、Authority 四问；
- 禁止 Mock 测试声称验证的行为、错误或结果；
- 区分 Subject 与 Collaborator；
- bug-fix 测试要求 FAIL -> PASS Red Proof；
- Controller mock Service 异常只算 Transport Evidence；
- 没有正确 seam 时不得制造假测试；
- 没有第二份完整 Gate。

### 13.3 Testing Guide 收敛

精简后的 `docs/test/testing-guide.md`：

- 不超过 300 行；
- 引用 `test-strategy.md` 当前真实的 Maven lane、Testcontainers 和 cleanup 规则，不复制第二份；
- 包含测试证据路由、Mock 边界和 Red Proof 操作；
- 不含固定比例、固定测试数量和逐层最小清单；
- 不含当前仓库不存在的基础设施实现；
- 不依赖外部项目或冻结源码理解规范。

以下搜索无结果：

```bash
rg -n '推荐比例|必须新增或更新|最小交付标准|每个服务保留 5 到 10 条|Postman|Newman' \
  docs/test/testing-guide.md
```

### 13.4 规则归属

- Root、Admin 和 Server `AGENTS.md` 不重复完整规则；
- Admin 文件不再引用 Frontend rule ID；
- Server 文件不再引用 Backend rule ID；
- Server 文件不再含有 `backend standard`、`backend rule` 等间接依赖；
- ADR 正向说明领域决定，不再称其为 `.coding` 例外；
- `test-strategy.md` 与 testing guide 职责明确：前者拥有技术 lane/隔离，后者拥有价值选择和证据解释。

### 13.5 范围

```bash
{
  git diff --name-only --diff-filter=ACDMRTUXB
  git ls-files --others --exclude-standard
} | sort -u
```

输出必须全部属于第 10 节的文档范围，不得出现生产、测试、构建或应用配置文件。

### 13.6 文档质量

```bash
git diff --check
git diff --no-index --check /dev/null docs/agents/guidance-consolidation-spec.md \
  || test $? -eq 1
```

必须成功。所有相对链接必须解析到存在文件；删除文件后无陈旧链接。

### 13.7 不运行应用测试

本次只改变 Agent 指令与文档，不改变应用或测试行为，因此不运行应用测试套件。若最终差异意外触及源码、测试、POM、package 或 CI workflow，立即停止并重新收窄范围。

## 14. 风险与控制

### 14.1 删除 `.coding` 后遗漏有效规则

控制：按第 5 节准入门逐项审计独有内容；先迁移 root/module/test/ADR owner，再删除旧目录；最终搜索所有外部规则引用。

### 14.2 把数百条规则重新塞进 `AGENTS.md`

控制：根只新增约 25 行 Test Evidence Gate；Server 与 Admin 各只新增一个短小的模块规则组。已被根规则、ADR 或工具覆盖的内容不迁移。

### 14.3 Test Value Gate 被误用为少写测试的借口

控制：跳过测试仍需说明现有哪个 Authoritative Test 证明 Contract，或为什么变化没有新增可观察行为。资金、权限、认证和状态流转不降低证据要求。

### 14.4 Red Proof 增加修复成本

控制：只对声称证明 bug fix 的目标测试执行最小 replay/mutation，不引入全仓 mutation suite，优先秒级 focused command。

### 14.5 Mock 被过度禁止

控制：允许 Mock 构造数据库、Provider、消息、时钟和网络等 Collaborator 事实或故障；禁止的是把 Mock 预编程结果冒充 Subject 行为。

### 14.6 失去通用模板

控制：实现前检查当前相邻代码和真实框架 API。只有当模板被至少两个当前模块实际复用并能执行验证时，才另立有证据的模板范围；不保留未使用的虚构框架模板。

### 14.7 规则未来再次膨胀

控制：新规则必须说明 Current Evidence、Stable Owner 和 Behavioral Signal。出现第二个合法例外时审查规则是否过宽，不默认增加第三个例外。

## 15. 实施授权

用户在发布 GitHub Issue #57 后明确授权按本规格实施。实施仍受第 10 节范围和第 13 节验收标准约束。
