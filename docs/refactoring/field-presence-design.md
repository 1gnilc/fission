# 第16项：字段契约、ID流转与序列化收尾

状态：2026-09-12，已按确认范围实施，复评记录见第9节。基线：90cafc2b；本批未提交、未推送。

依据：[重构标准](standards.md)第1、7、11、15、19、20条。[字段类型排查报告](../.tmp/architecture-field-types-20260912.html)记录当前证据；本批承接已确认的A（可空契约）、B（成功响应必填性）、C（ID转换）和D（重复序列化声明）。四项范围已分别确认，按所属feature完成实际关联修改。

## 1. 目标与保持的契约

前端请求 module 准确表达现有成功响应的字段保证，不让页面重复猜测字段是否存在。数据库、Server业务行为、HTTP字段名称、JSON输出、权限、空值含义和用户操作结果保持。

| 实际响应                   | TypeScript表达      |
| -------------------------- | ------------------- |
| 字段必有且值非空           | `field: T`          |
| 字段必有但值允许null       | `field: T \| null`  |
| 字段可能被省略，存在时非空 | `field?: T`         |
| 当前合同同时允许省略与null | `field?: T \| null` |

不能由Java引用类型、数据库允许NULL或字段名推断全部输出。实施时复核字段的成功赋值路径，以及类级、字段级和全局序列化规则。TypeScript声明不执行运行时校验，本次不新增响应校验框架或全局null转换。

## 2. Admin：补全真实null

以下7个字段当前为optional string，目标为必有键的 `string | null`：

| 请求文件 | 响应类型与字段 |
| --- | --- |
| `apps/admin/src/api/system/role.ts` | `Role.remark` |
| `apps/admin/src/api/system/permission.ts` | `Permission.remark`、`Permission.targetQualifier` |
| `apps/admin/src/api/system/menu.ts` | `Menu.updateTime` |
| `apps/admin/src/api/system/finance.ts` | `DepositAmountOption.updateTime`、`WithdrawalAmountOption.updateTime`、`LedgerEntry.remark` |

这些Vo没有NON_NULL规则，SQL或记录生命周期允许空值。列表返回null是现有契约，不通过改变后端省略策略来迎合旧TS声明。

## 3. 收紧成功响应中的optional

以下字段移除不符合实际输出的 `?`，并保留表中真实空值约束。

| 应用 / 请求文件 | 响应字段 | 目标 |
| --- | --- | --- |
| Mobile `api/core/customer.ts` | `Customer.balance`、`currency`、`depositTotal`、`withdrawTotal`、`invitationCode` | 必填string |
| 同上 | `Customer.paymentPasswordSet` | 必填boolean |
| 同上 | `TeamOverview.autoTier`、`highestTier` | 必填boolean |
| 同上 | `TeamOverview.referralTier` | 必填，复用`ReferralApi.Tier` |
| 同上 | `TeamOverview.currentTierRate` | 必填string |
| 同上 | `TeamOverview.nextTier` | `ReferralApi.Tier \| null` |
| 同上 | `TeamOverview.nextTierRemaining` | `string \| null` |
| 同上 | `TeamOverview.nextTierThreshold` | `number \| null` |
| Mobile `api/core/finance.ts` | `Deposit.paidTime`；`Withdrawal.paidTime`、`reviewTime`、`rejectionReason` | 必有键的`string \| null` |
| Admin `api/system/customer.ts` | `Detail.invitationCode` | 必填string |
| 同上 | `WithdrawalAccount.bankName` | 必有键的`string \| null` |
| Admin `api/system/finance.ts` | `Deposit.paidTime`、`source`；`DepositDetail.checkoutUrl`、`completionReason`、`providerTransactionNo` | 保留当前值类型与null，移除optional |
| 同上 | `ProviderCallbackLog.amount`、`providerAmount`、`contentType`、`paymentSubTransactionId`、`paymentNo`、`paymentType`、`outcome` | 保留当前值类型与null，移除optional |
| 同上 | 回调Payload响应的`contentType` | 必有键的`string \| null` |

Team的当前等级字段与下一等级字段不可混同：成功结果保证当前等级有值；最高等级时下一等级相关字段明确为null。

## 4. 请求类型与编辑流程联动

Role与Permission的创建/修改输入目前通过响应类型Omit派生。修正响应后，要在所属请求文件继续准确表达输入字段可省略的事实，避免把备注等输入错误变成必填。

- Role输入的`remark`、Permission输入的`remark`与`targetQualifier`保持可选，并表达Server现有允许的null。
- 必需的名称、code、访问目标等原约束保持；修改时目标ID仍按原要求提交。
- Permission查询由响应Pick/Partial派生的字段也一起核对，保持既有查询输入合同。
- 输入只在请求拥有处定义。当前输入和响应约束确有差异时，使用必要的用途类型或明确组合，不复制完整响应，也不按每层新增同义类型。
- 表单回填`remark: row.remark ?? ''`保留，它负责真实的文本框空值适配；提交时保持现有空字符串、null、省略字段的业务处理。
- 不因请求允许null就要求每个文本控件持有null。编辑值确有差异时按标准第7、16条表达，避免用类型断言掩盖控件合同。

## 5. 页面调整与必要保留

Mobile Team成功读取后，以下赋值直接采用响应：

```ts
referralTier.value = overview.referralTier;
autoTier.value = overview.autoTier;
currentTierRate.value = overview.currentTierRate;
highestTier.value = overview.highestTier;
```

删除这里的`regular`、`false`、`0.00`兜底，不改变页面加载前的状态。下一等级为null时的展示处理继续保留。

下列差异有当前依据，不机械清理：

- 整个`userInfo`尚未加载时，`auth.userInfo?.balance ?? '0.00'`仍可能有用；内部balance必填不等于对象始终存在。
- Customer头像、邮箱等按NON_NULL省略的字段保持optional。
- TeamCustomer在L2/L3时省略qualified，保持optional。
- DepositInitiation.checkoutUrl按NON_NULL省略，保持optional。
- Withdrawal列表没有transferAttempts，详情才有；不因共用前端类型而声称列表保证返回该字段。
- `updateTime ?? createTime`及文本框空值回填仍有实际用途。
- UserInfo定义、Store和请求层各自的登录输入保持此前确认的职责。
- 金额/比例保持string；Long计数和ID保持string；明确整数与分页契约保持number。

## 6. ID按确定的类型直接流转

Customer列表传入的ID、Drawer声明的customerId以及请求参数均为string。删除中间同类型String转换，不新增ID工具函数、同义类型或接入层。

| 范围 | 文件 | 修改 |
| --- | --- | --- |
| Customer抽屉 | `apps/admin/src/views/customer/modules/`下的`detail.vue`、`password.vue`、`team-drawer.vue`、`daily-earning-rate.vue`、`withdrawal-account.vue` | 从已声明`customerId: string`的Drawer数据直接赋值 |
| Menu查找与禁用集合 | `apps/admin/src/views/system/menu/modules/form.vue` | findMenu、collectBlocked按实际string及未选择状态声明参数，移除ID比较和Set写入中的String |
| Menu选项与回填 | 同上 | disabled查询、选项value和pid回填直接使用已有string |
| Menu父级入口 | `apps/admin/src/views/system/menu/index.vue` | parentId保留原string及根节点`'0'`规则，移除同类型转换 |

示例：

```ts
customerId.value = drawerApi.getData<{ customerId: string }>().customerId;

function findMenu(id: string | undefined) {
  return flatten(menus.value).find((item) => item.id === id);
}
```

新增菜单尚无id、未选择父级等当前合法状态仍保留。菜单禁止选择自身或后代、根节点值、父子类型限制及提交目标均保持。

第三方控件实际输出number/string混合类型时，保留进入业务数据位置的必要转换；后续使用确定的string。不全仓机械删除String，不借本项调整第三方控件封装或选择算法。

## 7. 比例字段由一个注解声明序列化

| 文件 | 字段 | 修改 |
| --- | --- | --- |
| `apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/vo/ProductVo.java` | dailyEarningRate | 删除`@JsonSerialize(using = ToStringSerializer.class)`，保留`@FormatBigDecimal` |
| `apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/CustomerDetailVo.java` | dailyEarningRateOverride | 同上；保留`@JsonInclude(JsonInclude.Include.ALWAYS)` |

同步删除这两个文件中失去用途的JsonSerialize、ToStringSerializer import。FormatBigDecimal已经通过组合注解选择FormatBigDecimalSerializer；不新增序列化器，不修改BigDecimal类型或统一格式化实现。

CustomerDetailVo的类级NON_NULL继续适用，dailyEarningRateOverride的字段级ALWAYS也保留：未设置覆盖率时输出显式null，不能变成省略字段。

已有FormattedDecimalResponseContractTest证明Product比例`1.00000`输出为`"1.00"`，扫描时5项聚焦验证通过。此项是删除重复声明，不宣称当前格式已经失效。实施时以真实Jackson验证清理前后输出保持，特别覆盖Customer字段的null与两位字符串。

## 8. 验证与交付

实施按实际影响检查响应类型、派生请求、编辑值、页面使用与测试fixture。完整成功响应fixture应提供真实必填字段；不使用Partial、any或断言绕过类型检查。

| 需要证明的合同 | 验证方式 |
| --- | --- |
| null与省略的区别来自真实Server输出 | 优先复用现有Vo/Jackson或Controller响应测试；缺失证据时在已有拥有者旁补最小用例，不以请求mock提供null充当Server证据 |
| Role/Permission输入仍允许省略、编辑空值行为保持 | 对照真实Dto及校验，复用实际表单提交测试；模拟Server返回只证明表单消费行为 |
| Team成功字段直接赋值，最高等级仍正确展示 | 复用Team页面和真实结果生成相关测试，区分成功响应与加载前状态 |
| 类型收紧后所有调用者可用 | Admin、Mobile类型检查，调整实际受影响的fixture |
| Customer目标ID与Menu父子选择保持 | 复用现有抽屉、菜单流程测试，验证实际传递值及自身/后代禁选；不为String删除单独编写同义测试 |
| 比例序列化声明清理后输出保持 | 复用真实Jackson测试验证Product与Customer覆盖率；保留两位string及显式null，不mock序列化结果 |

按影响运行formatter、lint、两应用typecheck和仓库`pnpm test`。新增或修改Server测试遵循测试证据指南；只有产生需要真实数据库、启动或浏览器证据的变化时再扩展验证，不为纯类型收紧新增重复测试层。

完成后更新docs/.tmp下独立排查报告与总纲：A–D分别按实际证据标记；不将本批通过等同于所有代码已经认证。报告仍保持本地忽略规则。

## 9. 实施结果与复评

A–D已完成，实际改动如下：

- 响应类型按字段声明必填、nullable或optional；金额与比例string及既有输出行为保持。
- RoleApi.Input、PermissionApi.Input复用原业务字段，并明确可选输入；未新增表单类型或重复字段副本。
- Admin角色选择的description使用 `role.remark ?? undefined` 适配Checklist控件，保留文本框空值回填。
- Mobile Team成功赋值的四处兜底已删除；最高等级、整个userInfo未加载等真实状态保持。
- Customer五处Drawer及Menu已类型化ID转换移除；菜单未选择状态、根节点、自身/后代禁选算法保持。其余String调用承担搜索或URL验证，未机械删除。
- Product及Customer比例字段仅保留FormatBigDecimal；Customer覆盖率的JsonInclude.ALWAYS继续保留。
- 收紧类型后，补全实际受影响的Mobile成功响应fixture，没有增加类型逃逸。

| 复评项 | 证据与限制 |
| --- | --- |
| 响应null / optional | 静态复核Vo、SQL与序列化规则；CustomerControllerTest证明覆盖率null键存在而email省略；ProviderCallbackLogControllerTest证明未关联金额与付款编号仍显式null。后两者是实际HTTP序列化证据，不声称mock提供了业务规则证明 |
| 比例输出 | 既有FormattedDecimalResponseContractTest保持通过；CustomerControllerTest用12.5验证输出12.50 |
| Team | 原页面成功读取测试及新增最高等级用例通过；最高等级呈现终止文案，无下一等级进度。请求mock提供结果事实，页面真实执行展示逻辑 |
| ID / 请求 | Customer现有Drawer调用测试、请求合同测试通过；Menu删除前后对string/undefined输入的比较等价，父子筛选和递归结构保持，未声称有新增Menu浏览器验收 |
| 测试 | pnpm test复验完整通过：workspace889、Mobile173以及Server快速测试。首次运行Mobile因未修改的market-subpages测试中Vant延迟回调访问已销毁window而非零退出；同一入口复跑未复现，未禁用或忽略错误 |
| 静态检查 | formatter、lint及Admin/Mobile typecheck按本批最终结果记录于排查报告 |

本批无SQL、路由、权限、事务或构建配置改变，未重新运行Testcontainers全套或浏览器全栈验证；不以本批结果替代先前金额迁移的验证范围。代码未提交、未推送。
