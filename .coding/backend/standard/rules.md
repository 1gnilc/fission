# Backend 可执行规则

## 规则格式

每条规则包含四个固定部分：

- **触发条件**：精确说明何时适用。
- **规范**：只使用“必须”“禁止”或“允许”。
- **验收**：给出可以判定通过或失败的检查条件。
- **案例**：引用 `examples/code-cases.md` 中的固化案例编号。

## 1. 资源分层与命名

### `STR-001` 持久化管理资源的类型和包

**触发条件**：新增一个同时具有 HTTP 管理入口、MyBatis-Plus 持久化和 Service 操作的资源。

**规范**：

- 必须使用同一个资源名 `<Resource>` 组成 `<Resource>Controller`、`<Resource>Service`、`<Resource>ServiceImpl`、`<Resource>Dao`、`<Resource>Bo`、`<Resource>Dto` 和 `<Resource>Vo`。
- 必须分别放入 `controller`、`service`、`service.impl`、`dao`、`entity.bo`、`entity.dto` 和 `entity.vo` 包。
- 有独立查询输入时，必须命名为 `<Resource>QueryDto`；有独立分页输入时，必须命名为 `<Resource>PageDto`。
- 禁止为同一资源在不同层使用不同名词。

**验收**：按资源名搜索生产源码；每个已存在的职责只有一个上述后缀类型，且包路径与后缀一致。

**完整案例**：`C01`、`C03`、`C14`。

### `STR-002` MyBatis-Plus 资源继承关系

**触发条件**：`STR-001` 被触发。

**规范**：

- DAO 必须标注 `@Mapper` 并扩展 `BaseMapper<<Resource>Bo>`。
- Service 接口必须扩展 `IService<<Resource>Bo>`。
- Service 实现必须标注 `@Service`，扩展 `ServiceImpl<<Resource>Dao, <Resource>Bo>`，并实现 `<Resource>Service`。
- 禁止为 `BaseMapper` 已提供的 CRUD 增加同义 DAO 方法。

**验收**：DAO、Service、Service 实现的泛型资源全部相同；空 DAO 只保留 `BaseMapper` 继承关系。

**完整案例**：`C01`、`C03`。

### `STR-003` Controller 和 Service 的依赖注入

**触发条件**：新增或修改 Controller，或者新增或修改 `service.impl` 下的 Service 实现。

**规范**：

- Controller 或 Service 实现自身声明的每个非静态字段必须是 `private final`。
- 必须通过显式构造器接收并逐一赋值这些非静态字段。
- 禁止在 Controller 或 Service 实现中使用字段注入或 Setter 注入。

**验收**：目标类中不存在字段上的 `@Autowired`；每个非静态字段都带有 `private final`，并出现在构造器参数和赋值语句中。

**完整案例**：`C01`、`C03`。

## 2. Controller 与 API

### `API-001` Controller 路由形态

**触发条件**：新增或修改 HTTP Controller。

**规范**：

- Controller 类必须标注 `@RestController` 和类级 `@RequestMapping`。
- Handler 必须使用 `@PostMapping` 声明操作路径。
- JSON 输入必须使用 `@RequestBody` DTO；路径 ID 必须使用显式名称的 `@PathVariable("...")`。

**验收**：逐个检查 Controller 的公开 Handler；三个要求全部满足。

**完整案例**：`C01`、`C14`。

### `API-002` Controller 职责和依赖边界

**触发条件**：`API-001` 被触发。

**规范**：

- Handler 必须只读取已注解的协议参数、调用注入的协作对象并构造 `R` 响应。
- Controller 禁止导入或调用 `dao` 包类型。
- Controller 禁止接收或返回 `entity.bo` 包类型。
- 业务必填、唯一性、资源存在性和内置资源状态校验必须由 Service 完成，禁止写在 Controller。

**验收**：Controller 不含 `Preconditions`、`@Transactional`、MyBatis 查询/更新调用、DAO 或 BO 引用。

**完整案例**：`C01`、`C03`。

### `API-003` 成功响应

**触发条件**：Controller 返回成功结果。

**规范**：

- 有返回数据时，必须返回 `R<T>` 并使用 `R.success(data)`；`T` 必须是 VO、`List<VO>`、`PageResult<VO>` 或 ID 集合。
- 创建、更新、删除或缓存清理没有返回数据时，必须返回 `R<?>` 并使用 `R.success()`。
- 禁止返回原始类型 `R`，禁止把 BO 作为成功响应数据。

**验收**：检查每个 Handler 的声明返回类型和所有返回语句，二者与操作是否有数据完全对应。

**完整案例**：`C01`、`C14`。

## 3. BO、DTO、VO 与枚举

### `MOD-001` BO 持久化模型

**触发条件**：新增持久化资源 BO。

**规范**：

- BO 必须标注 Lombok `@Data` 和 MyBatis-Plus `@TableName`，并实现 `Serializable`。
- 自增主键必须声明为 `Long id`，并标注 `@TableId(type = IdType.AUTO)`。
- 必须声明 `Integer del`、`Instant createTime` 和 `Instant updateTime`；创建时间必须标注 `@TableField(fill = FieldFill.INSERT)`，修改时间必须标注 `@TableField(fill = FieldFill.UPDATE)`。

**验收**：BO 的类注解、接口、主键类型/注解和审计字段类型/注解与上述声明逐项一致。

**完整案例**：`C01`。

### `MOD-002` 写入 DTO 与输出 VO 分离

**触发条件**：资源同时具有 HTTP 写入和输出。

**规范**：

- 写入模型必须使用 `<Resource>Dto`，输出模型必须使用 `<Resource>Vo`；两者必须是独立的 Lombok `@Data` 类。
- 同一资源的创建和完整更新必须共用 `<Resource>Dto`。
- 查询条件与写入字段不同时，必须使用独立 `<Resource>QueryDto`。
- 写入 DTO 禁止包含 `del`、`createTime`、`updateTime` 和 `builtIn` 服务端维护字段。

**验收**：Controller 写入参数、Service 写入参数和响应泛型分别引用 DTO 与 VO；写入 DTO 不含四个服务端维护字段。

**完整案例**：`C01`。

### `MOD-003` 请求和持久化字段类型

**触发条件**：新增请求 DTO 字段、BO 字段、主键或关联 ID。

**规范**：

- 主键和关联 ID 必须使用 `Long`。
- DTO 和 BO 中的布尔字段必须使用 `Boolean`，整数字段必须使用 `Integer`。
- 对可空 `Boolean` 的真值判断必须使用 `Boolean.TRUE.equals(value)`。
- 禁止依赖可空包装类型的自动拆箱。

**验收**：检查 DTO、BO 和业务判断；不存在 DTO/BO ID 的 `long`、DTO/BO 布尔字段的 `boolean` 或直接拆箱 `Boolean` 的条件表达式。

**完整案例**：`C01`、`C03`、`C04`。

### `MOD-004` 完整更新中的空值清除

**触发条件**：完整更新允许把某个可空 BO 字段清除为 `null`。

**规范**：该 BO 字段必须标注 `@TableField(updateStrategy = FieldStrategy.ALWAYS)`；禁止依赖 MyBatis-Plus 默认的非空更新策略。

**验收**：逐个比对完整更新赋值为 `null` 的字段和 BO 声明；每个字段都存在 `FieldStrategy.ALWAYS`。

**完整案例**：`C01`、`C03`。

### `MOD-005` 同时进入数据库和 JSON 的枚举

**触发条件**：枚举既是 BO 字段，又是 DTO/VO 的 JSON 字段。

**规范**：

- 枚举必须持有一个稳定字符串 `value`。
- `value` 必须同时标注 `@EnumValue` 和 `@JsonValue`。
- 必须提供标注 `@JsonCreator` 的字符串解析方法；输入为 `null` 或空白时返回 `null`，不支持的非空值抛出 `IllegalArgumentException`。
- 禁止依赖枚举常量名作为数据库值或 JSON 值。

**验收**：枚举值字段和解析方法四项要求全部存在；BO、DTO、VO 复用同一个枚举类型。

**完整案例**：`C02`。

## 4. Service、校验和查询

### `SVC-001` 业务校验归属

**触发条件**：新增或修改资源创建、更新、删除、查询或关系分配。

**规范**：请求对象、ID、资源存在性、内置状态、字段必填、长度、唯一性和关系目标存在性校验必须在拥有操作的 Service 实现中执行；禁止把这些校验拆到 Controller 或 DAO。

**验收**：每个写入 Handler 只委托；对应 Service 在首次持久化调用前完成该规则列出的请求对象、ID、存在性、内置状态、字段和关系校验。

**完整案例**：`C01`、`C03`、`C04`。

### `SVC-002` 客户端业务字符串校验和持久化顺序

**触发条件**：Customer 或 Admin API 创建或完整更新包含客户端业务字符串字段的资源。

**规范**：

- 必须按客户端提交的原值执行字段拥有的字符、长度和完整格式校验，并把通过校验的值原样持久化。
- 必须把 `null`、空字符串和仅空白字符串保留为不同输入；只有字段合同明确允许清空时，才允许使用 `null` 表示清空。
- 必填字符串必须按字段格式拒绝 `null`、空字符串及不符合格式的值；空白不具有独立规范化语义，只在字段格式不允许该字符时失败。
- 字符数上限必须使用 `codePointCount(0, value.length())` 校验。
- 可空字符串的长度校验必须先判断 `value == null`。
- 禁止在后端对客户端业务字符串执行 trim、strip、大小写转换、重排、重格式化或其他替换后再校验或持久化。
- Decimal Setting 输入和金额字符串允许由所属边界按有效数值精度校验，并以该边界规定的规范小数格式持久化。
- 协议解析、服务端生成的规范值及外部基础设施元数据允许由拥有其语义的边界规范化；禁止把这些例外扩大到客户端业务字符串。

**验收**：按方法执行顺序检查；DTO 中的客户端业务字符串在校验前未被修改，格式、长度和唯一性校验读取提交原值，持久化写入同一原值。生产代码不存在对这些字段调用 `BeanPropertyUtils.trimToNull`、`String.trim`、`String.strip` 或等价替换逻辑；Decimal Setting、金额、协议和基础设施例外位于其所属边界。

**完整案例**：`C03`。

### `SVC-003` 客户端可见校验消息

**触发条件**：新增或修改 RBAC 管理操作的客户端可见校验失败。

**规范**：

- 必须通过注入的 `I18nMessageService` 调用 `i18nMessageService.get("rbac.<resource>.<reason>", args...)` 获取消息。
- 请求对象缺失、选择 ID 缺失、字段必填、长度和唯一性错误必须使用 `Preconditions.checkArgument`。
- 内置资源禁止变更和关系分配状态错误必须使用 `Preconditions.checkCondition`。
- 新消息键必须在 `i18n/rbac/messages.properties` 中定义。
- 禁止在新增或修改的 RBAC 管理校验中写死客户端消息。

**验收**：搜索新增或修改的 `Preconditions` 调用；消息参数全部来自 `i18nMessageService.get`，每个键在默认 RBAC 消息文件中存在。

**完整案例**：`C03`、`C08`。

### `SVC-004` 写操作事务和事件顺序

**触发条件**：Service 操作执行创建、更新、逻辑删除、关系写入或授权事件发布中的任一项。

**规范**：

- Service 实现的公开写方法必须标注 `@Transactional`。
- 必须在全部校验通过后执行持久化。
- 必须在该操作的持久化和关系写入完成后发布事件。
- 禁止捕获持久化异常并返回成功。

**验收**：从写方法入口顺序检查“校验 -> 持久化/关系写入 -> `publishEvent`”；方法有 `@Transactional`，且没有把失败转成成功的 `catch`。

**完整案例**：`C03`、`C04`。

### `SVC-005` 内置资源和逻辑删除

**触发条件**：资源具有 `builtIn` 标记、逻辑删除字段和唯一 `code`。

**规范**：

- 创建普通资源时必须由 Service 设置 `builtIn` 为 `Boolean.FALSE`，禁止从 DTO 复制该值。
- 更新和删除前必须加载现有 BO，并禁止 `builtIn == true` 的资源被修改或删除。
- 删除前必须先把唯一 `code` 改为 `<原值>_del_<id>` 并持久化，再删除关系，最后逻辑删除资源。
- 删除事件必须在上述写入全部完成后发布。

**验收**：创建、更新、删除三个方法逐项符合上述赋值、校验和调用顺序。

**完整案例**：`C03`。

### `SVC-006` 可选查询条件和输出转换

**触发条件**：Service 使用 MyBatis-Plus Lambda API 实现可选条件列表查询。

**规范**：

- 字符串条件必须使用 `StringUtils.isNotBlank(value)` 控制 `eq` 或 `like` 是否启用。
- 可空布尔条件必须使用 `value != null` 控制 `eq` 是否启用。
- 查询到的 BO 必须转换成 VO 后返回，禁止直接返回 BO 给 Controller。

**验收**：每个可选条件都有对应的启用条件；返回链包含 BO 到 VO 的转换。

**完整案例**：`C03`。

### `SVC-007` 集合返回值

**触发条件**：Service 方法声明返回 `List<T>`，并存在“输入为空”或“无关联数据”的提前返回分支。

**规范**：提前返回必须使用 `List.of()`；禁止返回 `null`。

**验收**：检查所有提前返回分支，不存在 `return null`。

**完整案例**：`C03`、`C04`。

## 5. 持久化与关系替换

### `PER-001` Service 级 MyBatis-Plus API

**触发条件**：Service 实现执行单表 `eq`、`like`、`in`、指定列查询、按 ID 查询，或执行单表/批量创建、更新、删除。

**规范**：必须使用 `lambdaQuery()`、`lambdaUpdate()`、`list()`、`listByIds()`、`save()`、`saveBatch()`、`updateById()`、`removeById()` 或 `removeByIds()`；禁止为上述操作新增自定义 DAO 方法。

**验收**：上述单表条件和写入只使用 Service 级 API；自定义 DAO 方法不重复这些操作。

**完整案例**：`C03`、`C04`、`C05`。

### `PER-002` 自定义 Mapper XML

**触发条件**：新增或修改使用 `WITH RECURSIVE` 查询层级树的 DAO 方法。

**规范**：

- DAO 方法参数必须使用 `@Param` 明确命名。
- SQL 必须放在模块 `src/main/resources/mapper` 下的 XML 中。
- `<mapper namespace>` 必须等于 DAO 全限定名，语句 `id` 必须等于 DAO 方法名。
- 禁止使用 Mapper 注解内嵌 SQL 或 Java 字符串拼接 SQL。

**验收**：逐项比对 DAO 方法、XML 路径、namespace、语句 ID 和参数名。

**完整案例**：`C05`。

### `REL-001` 多对多关系完整替换

**触发条件**：一个请求用资源 ID 列表完整替换某个所有者的多对多关系。

**规范**：

- 必须先校验 DTO、所有者 ID、所有者存在性、所有者状态、列表中的 `null` 和全部目标 ID 的存在性；完成这些校验前禁止写数据库。
- `null` 或空列表必须转换为 `Set.of()`，语义为清空全部关系；非空列表必须转换为 Set 去重。
- 必须查询 `oldSet`，删除 `oldSet - newSet`，批量插入 `newSet - oldSet`。
- 删除差集为空时禁止执行删除；新增差集为空时禁止执行 `saveBatch`。
- 必须在关系写入完成后发布 `Action.REPLACE` 事件。

**验收**：按方法顺序确认“全部校验 -> old/new Set -> 删除差集 -> 新增差集 -> 事件”；空列表会删除全部旧关系且不新增记录。

**完整案例**：`C04`。

## 6. 授权事件与缓存重置

### `EVT-001` 授权数据变更事件

**触发条件**：写操作会改变权限、角色、用户或三类分配关系中的授权结果。

**规范**：必须在 Service 事务内、全部持久化完成后，通过 `ApplicationEventPublisher` 发布 `AuthorizationEvent.of(Type, Action, affectedId)`；全量清理允许发布无数据的 `Type.ALL`/`Action.CLEAR` 事件。

**验收**：事件 ID 按以下映射传递：`PERMISSION -> permissionId`，`ROLE`/`ROLE_PERMISSION`/`ROLE_MENU -> roleId`，`USER`/`USER_ROLE -> userId`，`ALL -> 无数据`；`Action` 与操作一致，发布语句位于最后一次持久化之后。

**完整案例**：`C03`、`C04`。

### `EVT-002` 事务提交后的权限缓存重置

**触发条件**：监听 `AuthorizationEvent` 并重置权限缓存。

**规范**：

- 监听方法必须使用 `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)`。
- 携带 ID 的事件和无数据全量事件必须使用泛型不同的两个 Handler。
- Handler 必须先由 `PermissionCacheResetPolicy` 生成命令，再由 `PermissionCacheResetExecutor` 执行本地重置，最后允许通过存在时的 Redis transport 发布同一命令。
- 禁止在 Listener 中重新实现事件到受影响用户的推导规则。

**验收**：检查两个 Handler 的注解和泛型；私有重置循环的调用顺序为 executor 后 optional transport。

**完整案例**：`C06`。

## 7. Spring 自动配置

### `CFG-001` RBAC Servlet 自动配置入口

**触发条件**：新增或修改 RBAC Servlet 自动配置入口。

**规范**：

- 必须使用 `@AutoConfiguration` 声明与授权、Servlet 授权和 MyBatis-Plus 自动配置的顺序。
- 必须使用 `@ConditionalOnWebApplication(type = SERVLET)` 和 `@ConditionalOnClass(SqlSessionFactory.class)` 限定激活条件。
- 必须扫描 `com.gnilc.auth.authz.rbac` 组件并排除 `@Configuration`，必须单独 `@MapperScan` DAO 包。
- 模块依赖配置必须通过 `@Import` 显式列出。
- 可替换的 `PermissionCacheService` Bean 必须使用 `@ConditionalOnMissingBean(PermissionCacheService.class)`。

**验收**：自动配置类的七项注解/属性和 Bean 条件与上述要求逐项一致。

**完整案例**：`C07`。

### `CFG-002` 自动配置注册

**触发条件**：新增或重命名 `@AutoConfiguration` 类。

**规范**：自动配置类全限定名必须在 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 中独占一行；禁止同时保留旧类名。

**验收**：导入文件中的类可以加载，且搜索旧类名无结果。

**完整案例**：`C07`。

## 8. 测试

### `TST-001` 测试位置和名称

**触发条件**：新增 Java 测试。

**规范**：

- 测试必须放在所属模块 `src/test/java`，包名必须镜像被测生产包。
- 隔离的类行为测试必须命名为 `<Target>Test`。
- Mapper/SQL 集成测试必须命名为 `<Resource>MapperIT`。
- HTTP 合同测试必须命名为 `<Resource>ApiIT`。
- Redis 传输集成测试必须命名为 `<Capability>RedisIT`。

**验收**：测试文件路径、package 声明、类名和被测类型逐项对应。

**完整案例**：`C09`、`C10`、`C11`、`C12`。

### `TST-002` 隔离行为测试

**触发条件**：被测行为不需要 Spring 容器、真实数据库或 Redis。

**规范**：必须使用 JUnit 5 直接构造被测对象，使用 Mockito 创建并验证依赖；禁止启动 Spring。测试方法名必须描述可观察行为。

**验收**：测试类没有 Spring 测试注解；依赖由 `mock` 创建；断言或 `verify` 覆盖目标行为。

**完整案例**：`C09`。

### `TST-003` Mapper XML 集成测试

**触发条件**：新增或修改同时使用 `WITH RECURSIVE` 和 `deleted` 参数控制 `del = 0` 条件的 Mapper XML 查询。

**规范**：必须使用 `@SpringBootTest(classes = RbacTestApplication.class)`、`@ActiveProfiles("test")`、`@ContextConfiguration(initializers = RbacContainerContextInitializer.class)` 和 `@Transactional`；必须插入真实层级数据并断言包含/排除逻辑删除分支。

**验收**：四个测试注解全部存在；至少一个断言覆盖自定义 SQL 的有效结果，一个断言覆盖空结果或逻辑删除分支。

**完整案例**：`C10`。

### `TST-004` HTTP 合同集成测试

**触发条件**：新增或修改 RBAC Controller 路由、请求 JSON、响应 JSON 或管理资源完整操作链。

**规范**：

- 测试必须标注 `@ApiTest`，扩展 `ApiTestSupport`，导入 `RestExceptionHandlingConfiguration`，并使用 `RbacTestApplication` 与 `RbacContainerContextInitializer`。
- HTTP 请求必须设置 JSON Content-Type，并通过公共请求方法断言 HTTP 200；创建、更新、删除和失败请求必须断言 `R.code` 业务码，查询请求必须断言 `R.data`。
- 完整操作链测试必须通过 Service 查询持久化结果，禁止只断言响应文本。

**验收**：测试类的注解/基类完整；成功、查询、更新、删除请求均断言业务码或响应数据，且至少一次直接读取 Service 验证状态。

**完整案例**：`C11`。

### `TST-005` Redis 传输集成测试

**触发条件**：新增或修改 Redis 权限缓存重置发布/订阅行为。

**规范**：

- 必须使用 `@SpringBootTest`、`@ActiveProfiles("test")` 和 `RedisContainerContextInitializer`。
- 每个测试前后必须通过 `RedisCleaner` 清空当前 Redis 数据库。
- 异步发布/订阅断言必须使用有超时的 Awaitility。
- 手工启动的 `RedisMessageListenerContainer` 必须在 `finally` 中停止并销毁。

**验收**：容器初始化、前后清理、超时断言和 `finally` 资源清理四项全部存在。

**完整案例**：`C12`。

### `TST-006` 资源校验回归测试

**触发条件**：新增或修改资源必填、字符串长度、内置资源保护或删除唯一值释放规则。

**规范**：

- 必填字符串必须覆盖纯空白输入，并验证没有 `save`、`updateById` 或事件发布。
- 长度上限必须同时覆盖恰好上限和超过上限；至少一个字符字段必须使用补充平面 Unicode 字符验证码点计数。
- 内置资源保护必须覆盖更新和删除失败。
- 逻辑删除唯一值释放必须断言 `_del_<id>` 后缀。

**验收**：四类测试均存在；纯空白和超长失败分支同时断言异常类型、消息和无写入副作用，内置资源失败分支断言异常类型和消息。

**完整案例**：`C13`。
