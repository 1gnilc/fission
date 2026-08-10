# 02. 模块边界与包结构

## 依赖方向

`BND-001 MUST` 典型调用方向为 Controller -> Service -> Persistence。Controller 不得直接访问 DAO，DAO 不得依赖 Service 或 Web 类型。

`BND-002 MUST` Controller 只负责传输协议、参数解析、Service 委托和响应构造；业务校验、状态转换、事务和外部资源协调由 Service 所有。

`BND-003 MUST` 模块之间通过明确的公共接口协作，不得导入另一模块的内部实现类、Mapper 或私有模型。

`BND-004 MUST` 通用工具不得依赖具体 Controller、路由、业务 Service 或页面模型。具有业务语义的帮助方法应留在所属模块。

`BND-005 MUST` 行为相似并不自动构成共享模块。只有语义稳定、调用方无关且已有真实复用时才允许提取。

## 推荐包结构

`BND-006 SHOULD` 单一业务资源可采用以下结构，并按实际需要删减空目录：

```text
base.package.feature
├── controller
├── service
│   └── impl
├── dao
├── entity
│   ├── bo
│   ├── dto
│   ├── vo
│   └── enums
├── event
├── config
└── support
```

`BND-007 MUST` 不得为了符合目录模板创建没有当前职责的空接口、空实现或占位配置。

`BND-008 MUST` 包名使用小写单词，并按稳定领域责任组织。不得使用 `misc`、`common2`、`new`、`temp` 等无法表达责任的包名。

## 公共与内部类型

`BND-009 MUST` 公共接口只暴露调用方需要的能力和模型。实现细节、缓存键、数据库对象和框架类型应保持包内或私有。

`BND-010 SHOULD` 仅供单个实现使用的协作类型优先保持包可见；确实存在跨包调用时再提升为 `public`。

`BND-011 MUST` 项目自有公共接口应使用稳定领域或协议术语，不得把可替换的厂商、缓存或数据库品牌写进业务接口名。

`BND-012 MUST` 运行环境对象与领域事实分离。Servlet 请求、数据库连接、缓存客户端和消息对象不得进入领域模型。

## 适配器边界

`BND-013 SHOULD` Web、消息、定时任务和外部服务等执行环境通过适配器进入业务边界。适配器负责协议转换，不拥有业务状态转换。

`BND-014 MUST` 包装第三方组件时，包装层只能改变其明确拥有的行为，不得无意缩小原组件可用的属性、事件或生命周期能力。
