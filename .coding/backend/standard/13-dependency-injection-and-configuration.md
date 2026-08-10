# 13. 依赖注入与配置

## Spring 依赖注入

`CFG-001 MUST` Spring Bean 使用构造器注入，依赖字段声明为 `private final`。禁止字段注入和普通业务 Bean 的 Setter 注入。

`CFG-002 MUST` 构造器参数顺序与字段顺序一致，并按主要业务依赖、协作服务、基础设施依赖的顺序组织。

`CFG-003 MUST` 只有存在多个同类型 Bean 时才使用 `@Qualifier` 或显式 Bean 名称，并使用能力名称而非实现细节名称。

`CFG-004 MUST` `@Lazy` 只能作为已分析循环依赖后的局部措施。新增循环依赖时应优先重新划分责任，而不是双向添加 `@Lazy`。

`CFG-005 MUST` 禁止静态 Service Locator、从 `ApplicationContext` 手工取 Bean 或在业务方法中构造框架管理依赖。

## 配置对象

`CFG-006 MUST` 相关外部配置通过类型化 Properties 对象绑定，包含单位、默认值和约束。不得在业务类中散落 `@Value` 字符串。

`CFG-007 MUST` 时间长度使用 `Duration`，数据大小使用明确单位类型，URL 使用 `URI`/`URL` 或经验证字符串，不使用无单位数字。

`CFG-008 MUST` 配置默认值只有在所有部署环境都安全时才允许提供。密钥、生产地址和安全策略不得使用开发默认值。

`CFG-009 MUST` 同一配置只保留一个来源。不得在代码常量、环境文件、启动脚本和文档中维护不同默认值。

## 配置类和自动配置

`CFG-010 SHOULD` 普通配置类使用 `@Configuration(proxyBeanMethods = false)`，除非确实依赖配置方法之间的代理调用。

`CFG-011 MUST` 可复用基础设施保持默认不激活，由运行模块显式 `@Import` 所需配置。不得通过聚合扫描意外启用全部能力。

`CFG-012 MUST` 条件 Bean 使用 `@ConditionalOnClass`、`@ConditionalOnBean`、`@ConditionalOnMissingBean` 等明确表达激活条件和可替换点。

`CFG-013 MUST` 自动配置的前后顺序只在真实生命周期依赖存在时声明，并由最小上下文测试验证。

`CFG-014 MUST` 配置类只负责组装依赖，不包含业务流程、数据初始化或运行时状态转换。

`CFG-015 MUST` 框架对象如 `ObjectMapper`、时钟、HTTP 客户端和执行器通过注入复用应用配置，不在组件字段初始化器中私自创建。
