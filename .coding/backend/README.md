# Java Backend 可执行编码规范

## 定位

本目录是一套可整体复制到其他项目的 Java 后端可执行编码规范。

规则和案例以 `apps/server/gnilc-auth/gnilc-auth-rbac` 的实际代码为提炼依据；案例代码已经固化在本目录，复制后不依赖 Novum 源码、外部网页或引用链接。

本目录不是业务需求、架构设计建议或通用 Java 教程。它只规定目标代码在触发相应场景时必须形成的可验证结构和执行顺序。

## 技术范围

本规范适用于明确采用以下技术和代码形态的项目或模块：

- Java 17 或更高版本；
- Spring Boot 3；
- Spring MVC；
- MyBatis-Plus；
- Lombok POJO；
- JUnit 5、Mockito、AssertJ；
- 需要时使用 Testcontainers、RestAssured、Redis 和 Awaitility。

本规范约束以下内容：

- Java 生产代码；
- MyBatis Mapper XML；
- Spring 自动配置导入文件；
- 模块国际化消息；
- Java 测试及测试配置。

本规范不约束前端、部署、Git、Issue、PR、端口或业务需求。

## 使用对象

- 编写或修改 Java 后端代码的 AI Agent；
- 编写或修改 Java 后端代码的开发人员；
- 审查 Java 后端代码的 AI Agent 和人工评审者；
- 将本规范迁移到其他项目的规范维护者。

## 迁移方式

1. 必须复制整个 `.coding/backend` 目录，保持 `README.md`、`standard/rules.md` 和 `examples/code-cases.md` 的相对位置不变。
2. 目标项目必须在自身的 Agent 指令或开发入口中明确声明采用 `.coding/backend/README.md`。
3. 目标项目必须先确认使用本规范列出的技术和代码形态；不存在对应能力的规则不会被触发。
4. 案例中的 `Permission`、`Role`、`Menu`、`User` 和 `RBAC` 是事实来源中的具体资源名。迁移时只允许替换为目标项目已经定义的资源名，禁止由规范创造业务概念。
5. 案例中的 `com.gnilc.auth.authz.rbac`、`ServletRbacAuthorizationAutoConfiguration` 和 `RbacTestApplication` 是事实来源中的项目标识。迁移时必须分别替换为目标项目已经存在的模块包名、自动配置类名和测试应用类名。
6. 案例中的 `R`、`PageResult`、`Preconditions`、`BeanPropertyUtils`、`I18nMessageService`、`ApiTestSupport` 和容器初始化器表示事实来源中的现有公共能力。目标项目存在语义等价能力时允许替换；不存在时，对应规则不适用，禁止根据名称猜测实现。
7. 目标项目的本地强制规则与本规范冲突时，必须由目标项目明确记录覆盖项；禁止同时执行互相冲突的两套规则。

## 具体用途

- 实现前：按变更类型定位被触发的规则，确定文件位置、类型名称和实现形态。
- 实现中：逐项满足规则中的“必须”和“禁止”，直接对照固化案例代码。
- 评审时：使用规则中的“验收”判定通过或失败，不接受风格偏好作为结论。
- 完成时：确认每条被触发规则均有对应案例，且没有引入本规范未定义的额外约束。

## 约束性措辞

- **必须**：触发条件成立时，代码需要满足全部要求。
- **禁止**：触发条件成立时，代码不得出现所述实现。
- **允许**：代码可以采用所述实现，但不强制采用。

“建议”“通常”“优先”“视情况”“合理”“必要时”等需要自行猜测的措辞不得定义规范。

## 执行方式

1. 打开唯一规范来源 `standard/rules.md`。
2. 根据每条规则的“触发条件”筛选适用规则。
3. 实现或评审规则中的每一项“必须”和“禁止”。
4. 按规则给出的案例编号，在 `examples/code-cases.md` 中对照案例代码。
5. 按“验收”逐项检查；任一项失败即不符合该规则。

## 文档职责

- `standard/rules.md`：唯一规范来源，定义全部可执行规则。
- `examples/code-cases.md`：自包含的固化案例代码，不新增规则。

除上述两个文件外，不维护速查矩阵、模板、反例、工作流、检查清单或变更日志，避免同一要求出现多个版本。
