# 图片对象键与展示地址命名扫描

日期：2026-09-10。范围：`apps/admin`、`apps/mobile`、`apps/server`。本文保留实施前的只读扫描事实；下文“当前”均指扫描时基线，不代表实施后的代码。用户随后确认第 13 项 [完整 spec](image-reference-design.md)，三组场景已进入实施与验证，交付结果由 spec 和实施记录维护。本扫描阶段没有运行测试或浏览器复现。

## 结论

除已讨论的 Product 外，发现 Admin 头像与 Customer 头像两组同类对象键字段。Customer 头像还出现在 Team 查询结果中，属于同一事实的关联输出，不另算一种业务图片。Admin 另有对象键被用作展示地址的实际接线缺陷，应与纯命名重构区分记录。

| 场景 | 当前对象键名称 | 展示地址 | 建议 |
| --- | --- | --- | --- |
| Product | `image` | `imageUrl` | 第 13 项：代码使用 `imageObjectKey`，数据库保留 `image` 并显式映射 |
| Admin 头像 | `avatar` | `avatarUrl` | 业务契约建议使用 `avatarObjectKey`；另修正框架用户信息的展示映射 |
| Customer／Team 头像 | `avatar` | `avatarUrl` | 业务契约建议使用 `avatarObjectKey`，连同表单、查询结果和注解同步 |
| Banner | `imageObjectKey` | `imageUrl` | 已明确，保留 |
| News 封面 | `coverImageObjectKey` | `coverImageUrl` | 已明确，保留 |
| Image 上传与管理 | `objectKey` | `url`／`uploadUrl` | Image 上下文已明确对象键与访问／上传地址，保留 |
| 富文本图片 | `data-object-key` | `src` | 存储引用与展示属性已区分，保留 |

## Admin：命名及真实接线问题

对象键在 [AdminBo](../../apps/server/fission-core/src/main/java/com/gnilc/fission/admin/entity/bo/AdminBo.java:71)、[AdminDto](../../apps/server/fission-core/src/main/java/com/gnilc/fission/admin/entity/dto/AdminDto.java:37)、[AdminVo](../../apps/server/fission-core/src/main/java/com/gnilc/fission/admin/entity/vo/AdminVo.java:46) 中均名为 `avatar`。VO 通过 `@ObjectKeyToUrl("avatar")` 派生 `avatarUrl`。管理表单和个人资料表单当前直接编辑对象键文本，不是图片上传控件。

[getAdminUserInfo](../../apps/admin/src/api/core/admin.ts:39) 直接返回接口结果，[auth.getUserInfo](../../apps/admin/src/store/auth.ts:112) 将结果原样交给框架用户 Store；[顶部布局](../../apps/admin/src/layouts/basic.vue:42) 与 [默认仪表盘](../../apps/admin/src/views/dashboard/modules/default-dashboard.vue:34) 则读取 `userInfo.avatar` 作为展示地址。

例如接口返回 `avatar = "images/admin.png"`、`avatarUrl = "https://cdn.example.test/images/admin.png"`，当前界面会将前者作为图片 src，按页面位置解析相对地址，没有使用后端派生的访问地址。这是生产代码中的接线错误；本轮没有启动页面验证实际请求或图片加载结果。

[auth.test.ts](../../apps/admin/src/store/auth.test.ts:64) 的既有 mock 却提供 `avatar = URL` 与 `avatarObjectKey = key`，不符合当前接口的 `avatar = key` 与 `avatarUrl = URL`。该测试不能证明真实响应的展示映射正确。未来修复应使用真实接口形状，由真实适配代码完成映射，再按测试证据门槛记录候选前后结果。

建议业务 API 使用 `avatarObjectKey` 与 `avatarUrl`，在应用与框架协作边界明确将访问地址提供给框架的 `avatar`。框架 `avatar` 的展示含义应保留，不能全局替换。个人资料表单回填也需继续使用业务对象键，不能把框架展示 URL 重新作为输入提交。

同时存在文字遗留：[个人资料表单](../../apps/admin/src/views/_core/profile/base-setting.vue:42) 使用 `page.profile.form.avatarUrl`，其中文值却为“头像对象键”；AdminDto 的旧注释仍称“头像地址”。这些可作为同一字段改名的关联清理。

Admin 当前对象键校验与 Customer／Product 的 READY 校验并不相同；本轮不将校验收紧、禁止 URL 输入或新增上传能力混入命名建议。AdminDto 的输入是否出现标记、自定义 setter 与清空规则也须在未来批次保留。

## Customer：同一对象键在多处输出

相关 Server 类型为 `CustomerBo`、`CustomerProfileDto`、`CustomerInfoVo`、`CustomerSummaryVo`、`CustomerDetailVo`、`TeamCustomerVo`。它们的 `avatar` 都指 Customer 的头像对象键，响应另派生 `avatarUrl`。

真实值链见 [Customer Profile 更新](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/service/impl/CustomerServiceImpl.java:271) 与 [Mobile 上传处理](../../apps/mobile/src/views/my/setting/index.vue:193)：上传的 `image.objectKey` 写入 `profile.avatar`，随后提交；`image.url` 写入 `profile.avatarUrl` 供展示。Mobile 当前两种值的用途正确，未发现这条链路用错。

命名影响范围包括 Mobile 的 Customer／TeamCustomer API 类型、更新资料输入、设置页的编辑值和已保存值，以及 Admin 的 Customer API 类型。设置入口标识 `'avatar'`、头像上传文件变量与 CSS 表达头像交互，不是对象键字段，不机械改名。

[TeamCustomerMapper.xml](../../apps/server/fission-core/src/main/resources/mapper/TeamCustomerMapper.xml:116) 直接查询 `member.avatar` 并填充 `TeamCustomerVo`。如果将来保留数据库列 `avatar`，除了 BO 上的 `@TableField`，还必须处理该 SQL 投影的列别名或结果映射。BO 已有 `FieldStrategy.ALWAYS` 用于清空头像，改名时不能丢失。

数据库 `sys_admin.avatar` 与 `nv_customer.avatar` 的对象键含义已在 `10_image.sql` 中明确；`02_admin.sql` 仍有“头像地址”的旧注释。建议两个头像批次沿用 Product 的存储边界，保留列名并明确映射，但这只是扫描建议，尚未确定新增实施范围。

## 扫描方法与限制

交叉检查了 Server 的 `@ObjectKeyToUrl` 注解、图片 READY 校验、BO／DTO／VO 中图片相关字段、部署 SQL、DAO/XML 以及两端上传结果、API 类型、表单提交和展示引用。Banner、News 与正文图片分别核对了实际对象键使用，未仅凭注释判断。

菜单 `icon`、本地图片资源、框架展示 `avatar`、UI 控件及 CSS 的图片名称没有作为对象键字段列入。此次未发现上述三组业务之外的同类 Managed Image 字段，不代表已审查所有名称或所有数据类型问题。没有新增领域概念，无须新增 CONTEXT 词条或 ADR。
