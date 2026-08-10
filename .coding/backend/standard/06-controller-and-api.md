# 06. Controller 与 API

## Controller 职责

`API-001 MUST` Controller 只处理传输协议：读取路径、查询参数、请求体和身份上下文，调用一个明确的 Service 操作，并构造响应。

`API-002 MUST` Controller 不得包含业务状态转换、唯一性查询、事务、缓存失效、事件发布、跨资源写入或数据库访问。

`API-003 MUST` Controller 依赖通过构造器注入并声明为 `private final`。不得使用字段注入。

`API-004 MUST` Controller 不得捕获能够由统一异常处理器分类的业务异常，也不得把失败转换为成功响应。

## 路由和方法

`API-005 MUST` 一个项目必须选择并统一资源式路由或动作式路由。不得在同一 API 域中为相同行为混用 `/resources/{id}`、`/resource/remove/{id}` 等不同约定。

`API-006 MUST` Controller 方法名表达业务行为，不重复 HTTP 动词。例如使用 `createResource`，不使用 `postCreateResource`。

`API-007 MUST` 路径变量、查询参数和请求体使用明确注解。公共参数名应与路由占位符和 DTO 字段一致。

`API-008 MUST` 请求 Content-Type、响应 Content-Type 和允许的 HTTP 方法应由路由合同明确，不得依赖客户端猜测。

## 请求模型和校验

`API-009 MUST` Controller 接收 DTO 或明确的协议类型，不接收 BO，也不允许客户端绑定服务端维护字段。

`API-010 MUST` 传输层负责“能否解析”的校验，例如 JSON 格式、参数类型和媒体类型；Service 负责业务必填、关联存在性、状态和唯一性校验。

`API-011 MUST` Bean Validation 与 Service 校验不得重复维护同一业务规则。若目标项目采用 Bean Validation，其职责应限于稳定的传输合同，并由统一异常处理器转换。

`API-012 MUST` 当前身份、租户或操作人应从可信上下文获取，不得接受请求体中的同名字段作为授权依据。

## 响应合同

`API-013 MUST` API 使用统一的泛型响应结构。成功无数据时使用明确的 `Void`/空数据合同，不使用原始类型或不受约束的 `Object`。

`API-014 MUST` HTTP 状态表示传输结果，JSON 业务码表示应用结果。不得把业务码误当 HTTP 状态，也不得始终返回 HTTP 200 掩盖协议级错误。

`API-015 MUST` Controller 返回 VO、标量、ID 集合或分页结果，不返回 BO、Mapper 结果包装器或框架内部异常。

`API-016 MUST` 分页响应遵循 `TYP-003` 和 `MDL-010`；Controller 不得重新计算或重新命名分页元数据。

`API-017 MUST` 错误响应保持稳定形状，至少能表达业务码和用户可理解消息；字段级错误应使用结构化数据，不拼接成不可解析字符串。

`API-018 SHOULD` 创建、更新和删除成功后仅返回调用方当前确实需要的数据。不得默认回传完整持久化对象。
