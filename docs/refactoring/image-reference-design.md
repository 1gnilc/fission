# 图片对象键命名与 Admin 头像展示 · 第 13 项完整实施 spec

状态：2026-09-10，完整 spec 已获用户确认，Product、Customer／Team 与 Admin 已按下述范围实施并通过验证；用户已要求本地提交，不推送，提交记录以 Git 历史为准。三个场景均保留数据库列并显式映射，本文替代原 Product 单项 spec。最终证据见 [实施记录](review-notes.md#图片对象键命名与-admin-头像展示--第-13-项实施记录)。

依据：[重构标准](standards.md) 第 15、16、18–20 条，以及 [ADR-0019](../adr/0019-manage-images-by-s3-object-key.md) 的图片对象键契约。

## 问题与目标

Product 的 `image` 当前保存 Managed Image Object Key。Admin 上传后提交 `uploaded.objectKey`，Server 校验图片 READY 状态后保存，响应通过 `imageUrl` 提供展示地址。未发现对象键与 URL 用错的代码证据；不足在于 `ProductDto.image` 与 `ProductCreateInput.image` 单独出现时，名称未明确要求对象键。

本项统一 Product 代码及 HTTP 契约中的对象键字段为 `imageObjectKey`，Admin 与 Customer 的头像对象键字段为 `avatarObjectKey`；继续使用 `imageUrl`／`avatarUrl` 表达派生展示地址。数据库保持原有存储契约。详细扫描证据见 [扫描记录](image-key-scan.md)。

Admin 还存在真实静态接线错误：业务 API 的 `avatar` 保存对象键，auth Store 却将其原样交给框架，顶部头像与默认仪表盘将其用作图片地址。本轮修正这一边界；扫描阶段尚未做浏览器复现，不将 Product／Customer 的纯命名调整描述为故障修复。

| 范围           | 代码与 JSON 对象键字段 | BO 对应数据库列      | 展示字段    |
| -------------- | ---------------------- | -------------------- | ----------- |
| Product        | `imageObjectKey`       | `nv_product.image`   | `imageUrl`  |
| Admin          | `avatarObjectKey`      | `sys_admin.avatar`   | `avatarUrl` |
| Customer／Team | `avatarObjectKey`      | `nv_customer.avatar` | `avatarUrl` |

## Product

- `ProductBo.image` 改为 `imageObjectKey`，声明 `@TableField("image")`。`nv_product.image` 的列名、类型、长度、非空约束及已有值均保持；不修改 DDL，不增加数据库迁移。
- `ProductDto`、`ProductVo` 中同一字段改为 `imageObjectKey`；URL 字段保留 `imageUrl`，注解改为 `@ObjectKeyToUrl("imageObjectKey")`。
- 同步 Service 中 getter/setter、输入应用、输出映射、对象键比较和校验参数。`validateReadyImage` 保留行为名称，其参数改为 `imageObjectKey`。
- `ProductDao.selectByIdForUpdate` 当前使用自定义 `@Select("SELECT * ... FOR UPDATE")`。除 BO 的 MyBatis-Plus 字段映射外，为该查询显式配置 `image → imageObjectKey` 结果映射；不能假定自定义查询会自动使用生成 CRUD 的映射。保持查询条件、加锁及事务行为。
- 保留真实持久化 BO、输入 DTO 与输出 VO 的职责，不调整类拆分或读取路径。

### HTTP 与前端

- Product 创建、修改请求改用 JSON 字段 `imageObjectKey`。分页、列表以及订单和账本内嵌 Product 的响应同步改名，仍返回 `imageUrl`。路径、方法、权限、字段值与数据类型保持。
- Admin `MarketApi.Product`、创建及修改输入同步字段名；表单隐藏字段、图片必填判断、上传结果提交、已有值回填和预览文件名使用 `imageObjectKey`。
- Admin 的实际编辑类型 `ProductForm` 改为 `ProductFormValues`，保留上传控件 `files` 等编辑字段，继续与请求输入区分；同步引用，不新增同义类型。
- Mobile `Product` 类型及关联测试数据同步 `imageObjectKey`；实际图片展示继续使用 `imageUrl`，无须为改名修改展示逻辑。
- 前后端配套交付新字段，不增加旧 JSON 字段别名、双读或转换层。图片上传 API 的 `objectKey` 已有明确上下文，保留原名。

## Customer／Team

- `CustomerBo.avatar` 改为 `avatarObjectKey`，使用 `@TableField(value = "avatar", updateStrategy = FieldStrategy.ALWAYS)`，保留清空头像写入 `null` 的行为。
- 同步 `CustomerProfileDto`、`CustomerInfoVo`、`CustomerSummaryVo`、`CustomerDetailVo`、`TeamCustomerVo` 的字段、URL 派生注解、Service 映射、更新与校验引用。
- Team XML 的 `member.avatar` 显式投影为 `avatar_object_key`，其他实际受影响的自定义查询同样核查映射；原查询条件、排序及数据范围保持。
- 实施核查确认 `CustomerMapper.selectReferralAncestors` 通过 `ancestor.*` 返回 BO，也已配置 `avatar → avatarObjectKey` 的 XML 结果映射。
- Mobile Customer／TeamCustomer 类型、更新资料输入、设置页编辑值与已保存值同步改名；上传后保存对象键，显示使用 URL，清空时仍按原契约提交 `null`。Admin Customer API 类型和实际消费者同步。
- 数据库列 `nv_customer.avatar`、READY 校验、头像清空与资料保存流程保持。头像设置入口标识、文件对象变量、CSS 等不代表对象键字段，保留其原含义。

## Admin

- `AdminBo.avatar` 改为 `avatarObjectKey`，使用 `@TableField(value = "avatar", updateStrategy = FieldStrategy.ALWAYS)`。数据库列 `sys_admin.avatar` 保持。
- `AdminDto` 与 `AdminVo`、Service 读写映射、校验参数及 VO 注解同步；`avatarSpecified` 改为 `avatarObjectKeySpecified`，自定义 JSON setter 同步改名，保留字段缺省、显式清空及原输入处理规则。该标记继续不进入 JSON。
- Admin API 的创建、修改、个人资料输入与用户信息、管理查询响应统一字段；系统 Admin 表单与个人资料表单按对象键回填和提交。
- 在 auth Store 将业务结果交给框架用户 Store 的现有边界，明确以 `admin.avatarUrl` 提供框架 `avatar`。复用现有框架用户类型与 Store，不新增镜像 Store 或同义业务类型。框架头像字段和组件保持展示 URL 的职责。
- `auth.getUserInfo` 继续返回业务信息供现有调用者使用；个人资料初次加载和保存后回填都取得业务 `avatarObjectKey`，避免提交框架展示 URL。核对全部消费者及登录／恢复会话路径。
- 实施核查发现 Server 将 AdminVo JSON 缓存在 Redis 30 分钟。为避免字段改名后读取旧 `avatar` 结构，仅将用户信息缓存切换到 `sys:admin:user-info:v2:`；同一拥有者的读取、失效和延迟删除继续统一使用其 key 方法。旧缓存按原 TTL 过期，不双读、不转换旧 JSON，不改角色与菜单缓存。
- 顶部头像和默认仪表盘通过框架 `avatar` 得到派生 URL；保持已有默认头像与空值展示规则，不增加新的回退方案。
- 修正描述对象键却叫 `page.profile.form.avatarUrl` 的文案键及其引用，目标为 `page.profile.form.avatarObjectKey`，保持文案值；清理 DTO 等受影响字段的“头像地址”旧注释。`02_admin.sql` 如保留该字段注释，同步为“头像对象键”，仅修改注释文本，不改列名、结构、数据或增加迁移。
- 保留当前对象键文本输入方式及 Admin 现有校验，不增加图片上传、READY 校验或 URL 禁止规则。

## 保持的行为与范围

创建继续验证 READY 图片；修改继续仅在对象键发生变化时重新验证。保留原对象键的值、图片生命周期、URL 派生方式、已使用产品的编辑限制、上传及保存流程、失败行为和权限能力。

图片展示 slot、CSS、用户可见文案、`uploadImage`、`validateImage` 和图片错误消息 key 保留其现有含义，不机械改为 ObjectKey。Banner、News、Image 模块与富文本的对象键字段已明确，保持。金额与费率类型对齐归第 16 项。

三个场景只同步受影响的实际引用，不按客户端拆分类，也不合并 BO／DTO／VO。前后端新字段同时交付，不增加旧 JSON 字段兼容别名；接口路径、方法、权限、事务、字段值与数据类型保持。数据库列及现有数据原样保留，没有对象搬迁或重传。Admin 头像展示由错误的对象键修正为既有派生 URL，其余操作结果保持。

## 验收与证据

- 优先调整并复用现有 Market API、Product Service、Admin 请求契约与表单、Mobile Market 测试。协作者仅提供外部事实，真实代码完成取键、保存、映射及展示决策。
- 真实 MySQL 路径验证 `imageObjectKey` 写入既有 `image` 列，普通读取与 `selectByIdForUpdate` 均正确取回原键。自定义查询映射遗漏是本项需要覆盖的具体回归；优先由既有真实更新流程证明，不重复建立同义测试。
- HTTP 验证新请求字段及顶层、内嵌 Product 的响应字段，确认 URL 注解仍从正确对象键派生；Admin 验证未换图提交原键、换图提交上传返回键。
- Customer 使用真实持久化／HTTP 路径验证对象键读取、更新、清空、Team SQL 投影及 URL 派生；Mobile 现有设置流程验证上传取键、原键保存与清空。优先复用权威测试，不在各层重复验证同一规则。
- Admin 使用真实接口形状修正现有 auth 测试数据：输入为 `avatarObjectKey = key`、`avatarUrl = URL`，真实适配产生框架 `avatar = URL`。验证 auth 返回业务信息、个人资料保存后仍回填并提交对象键，以及缺省不改／明确清空规则。
- Admin 展示缺陷的聚焦测试先以当前真实接口形状在修复前运行，再在候选上运行，记录 `修复前 → FAIL`、`候选 → PASS`；若回放不可行，按仓库规则对映射做定向变异。测试不得由 mock 直接提供待验证的转换结果。必要的真实页面接线证据用于证明消费该值，不以静态扫描替代已完成的浏览器复现。
- 按受影响模块完成格式、静态检查、类型检查及必要测试；不以新建临时库成功代替对旧列映射的验证。测试或浏览器验证未执行的部分如实记录限制。
- 搜索旧属性访问、JSON 字符串、表单字段名及注解引用，排除残留；数据库列及图片展示的合法 `image` 引用保留。
- 更新实施记录与 `docs/.tmp/architecture-refactoring-overview-20260907.html`。无新领域概念，无须新增词条或 ADR。完成后不自动提交或推送。
