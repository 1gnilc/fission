# 离线案例

案例使用中性的 `CatalogItem` 资源解释代码结构，不代表任何目标项目的业务模型。

## 目录

- [`portable-support-contracts.md`](portable-support-contracts.md)：所有案例共同使用的响应、异常、消息和校验语义。
- `complete-module/`：从模型、Controller、Service、持久化到测试的完整模块切片。
- `workflows/`：创建、更新、删除、关系替换和事务后缓存失效流程。
- `anti-patterns/`：不应复制的常见写法和修正方案。

## 使用方式

案例代码是可独立阅读的 Java 风格伪代码。包名使用 `com.example`，公共支持类型在本目录中完整定义。迁移到项目时，应把语义类型映射为项目自己的统一响应、异常和消息基础设施，不要同时保留两套公共组件。
