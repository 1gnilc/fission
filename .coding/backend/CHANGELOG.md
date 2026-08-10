# Changelog

## Unreleased

- 调整 `NAM-007`、`NAM-008` 和 `MDL-007`：新增和完整更新统一使用 `<Resource>Dto`，不再使用固化操作用途的 `Create<Resource>Dto` 或 `Update<Resource>Dto`。
- 新增 `ENG-018`，要求实现前检索并优先复用项目、JDK、框架和现有依赖能力，禁止为简单功能重复实现或新增依赖。
- 新增 `VAL-019`，统一请求体业务字段的 Service 显式校验入口，禁止 Controller 建立并行 JSR 303 校验路径。

## 1.0.0

- 建立 Java 17、Spring Boot 3、MyBatis-Plus 后端编码规范。
- 提供正式规则、速查矩阵、离线案例、代码模板和检查清单。
- 所有内容移除具体项目、业务模块、业务功能和项目专用工具依赖。
