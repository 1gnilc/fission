# 重构评审记录与代码案例

记录日期：2026-09-08。最近更新日期：2026-09-10。第 1、15 条补齐 Server 字段类型和前后端 JSON 类型贯通要求；方案 B 和 Input 说明继续适用。其他案例保留早期审视记录，其中已回滚的类型和路径不代表当前实现。

本文件保存讨论依据及复评线索，不构成另一套执行规则。正式标准以 [standards.md](standards.md) 为准。案例包含尚未按最终标准调整的源码，不能把现有实现或示例名称直接当作最终方案。

## 当时的工作状态

统计读模型合并已提交为 `af3b50c8`；第二项业务命名和职责调整仍未提交，待按正式标准复评。本文档整理没有追加业务代码修改、提交、推送或自动回滚。

## 数据类型

### 1. 数据类型总原则

正式要求见 [标准第 1 条](standards.md#1-数据类型总原则)。评审时分别回答两个问题：

1. 删除这个类型，会失去哪项当前真实职责或已明确的契约？这决定类型是否需要保留。
2. 在当前这条读取路径里，使用这个类型完成了什么必要处理？这决定该路径是否需要经过它。

| 类型 | 当前职责依据 | 类型判断 |
| --- | --- | --- |
| [NewsBo](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/entity/bo/NewsBo.java) | 映射 `nv_news` 记录，并由 [createNews、updateNews、enableNews、disableNews](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/service/impl/NewsServiceImpl.java) 用于创建、修改及启停处理。 | 有真实持久化和业务处理职责，保留。 |
| [NewsVo](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/entity/vo/NewsVo.java) | 表达对外新闻结果；本项目分别维护持久化和 HTTP 输出契约。 | 保留；当前字段是否恰好与 BO 相同，不单独决定其去留。 |
| 已删除的 `StatisticsRangeSummaryBo`、`StatisticsTrendPointBo` | 仅承接统计聚合结果，再向对应输出复制字段，没有独立的持久化或业务处理职责。 | 合并到对应 Vo，删除同义中间类型。 |

“共用”是在相应契约内复用同一数据表示，不要求所有业务使用一个大类，也不取消本项目既定的持久化与 HTTP 输出隔离。新增调用层、数据来自 SQL 或来自另一项查询，都不自动证明需要新增类型。

数据库映射标记或 `Bo` 名称本身不能替代真实使用证据；同样，类型当前字段相同，也不能替代对其契约和用途的判断。News 的类型判断与列表读取路径判断可以得出不同结论，见下方第 3 条。

### 2. 输入数据范围

以发起 Deposit（充值）为例：

| 调用者提交 | 系统确定               |
| ---------- | ---------------------- |
| 充值金额   | 当前客户 ID            |
| 支付渠道   | 充值状态               |
| 跳转地址   | 累计实收金额、创建时间 |

判断依据是该次操作中由谁确定这个值。发起充值的当前客户 ID 从身份取得；调整指定客户余额时，目标客户 ID 则属于允许提交的数据。

输入类型不与操作数量一一对应。增加余额和扣减余额都提交“目标客户 ID＋正数金额”，可以共用这份输入类型；增加还是扣减由调用的操作决定。是否共用仍按正式标准的数据类型总原则判断。

### 3. 查询结果

正式要求见 [标准第 3 条](standards.md#3-查询结果)。这里评估面向对外返回的业务查询，不把所有 DAO 返回值都视为应与响应合并的结果。

**统计：同义中间类型没有独立职责。**

```text
原读取路径：SQL → StatisticsRangeSummaryBo → 字段复制 → StatisticsRangeSummaryVo
当前读取路径：SQL → StatisticsRangeSummaryVo → HTTP 响应
```

[StatisticsDao](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/dao/StatisticsDao.java) 和 [StatisticsMapper.xml](../../apps/server/fission-core/src/main/resources/mapper/StatisticsMapper.xml) 当前直接使用 `StatisticsRangeSummaryVo`、`StatisticsTrendPointVo`，不再维护仅供复制的 BO 表示。

[统计概览](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/service/StatisticsService.java#L45) 同样返回 `StatisticsOverviewVo`，SQL 填入统计指标后，由统计代码补入 `currentOnlineCustomerCount`。这个现有例子说明：SQL 阶段没有填齐最终响应，不构成另建查询类型的理由；补入字段也不意味着需要复制一个新对象。

**News：保留持久化类型，简化纯列表读取路径。**

重构前 `getNewsPage` 的路径是：

```text
NewsDao.selectAdminPage → NewsBo → 复制基础字段、组合语言内容 → NewsVo
```

`NewsBo` 在新闻创建、修改和启停操作中的作用独立存在。`NewsVo` 中多出的 `variants`、`coverImageUrl` 则由关联查询和既有输出处理补齐。这些补入字段可以保留在同一个输出对象中，不能单独用来证明列表查询必须先构造一份 BO。

当前 [getNewsPage](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/service/impl/NewsServiceImpl.java#L63) 已按第 3 条简化为：

```text
列表读取：SQL 直接填充 NewsVo → 补齐语言内容、派生图片地址 → HTTP
持久化处理：创建、修改、启停等操作 → NewsBo → 数据库
```

`NewsDao.selectNewsPage` 直接填充 `NewsVo`，同一结果对象继续补齐语言内容及派生图片地址；`NewsBo` 保留真实持久化职责。原有语言排序与富文本呈现继续执行，SQL 的筛选、排序与分页方式保持。具体实施与验证状态见下方 News 批次记录。

**字段完全相同：按既定契约处理。**

以下是讨论中给出的假设，用于说明规则边界，并非声称当前 News 的 BO 和 VO 字段完全相同。

| 假设条件 | 类型判断 | 读取或处理路径 |
| --- | --- | --- |
| `XxxBo` 是真实持久化记录，`XxxVo` 是 HTTP 输出；两者字段当前相同。 | 本项目分别维护这两个契约，保留两者，HTTP 仍返回 Vo。 | 纯读取优先直接填充 Vo，BO 留在确有需要的持久化或业务处理路径。 |
| 名为 `XxxBo` 的类型仅用于装载与输出相同的查询结果，没有独立职责。 | 删除该同义中间类型，合并到相应 Vo。 | SQL 和响应共用一份 Vo。 |
| 操作确实需要先读取或修改 BO 来执行业务规则，再返回结果。 | 保留执行规则需要的 BO 和相应响应 Vo。 | 必要的 BO→VO 映射可以保留，不为省略复制而额外查询数据库。 |

以上结论遵循 [Server 的 HTTP 输出约束](../../apps/server/AGENTS.md#api-contracts)。第 1 条判断类型独立性，第 3 条判断一次面向输出的读取是否需要中间表示；类型存在不等于所有读取必须经过它，字段复制也不自动证明类型应被删除。

### 4. 持久化记录在业务处理中的使用

持久化记录类是供数据库读写使用的类。例如，当前 `DepositBo` 映射充值记录，`WithdrawalBo` 映射提现记录。这里仅使用现有名称说明用途，后缀仍未确定。

项目中的具体例子是拒绝提现，以下调用链已经采用同一个持久化记录类型：

1. [WithdrawalMapper.xml](../../apps/server/fission-core/src/main/resources/mapper/WithdrawalMapper.xml#L80) 的 `selectByIdForUpdate` 执行 `SELECT * FROM nv_withdrawal WHERE id = #{id} FOR UPDATE`，结果映射为 `WithdrawalBo`。
2. requireRejectable（历史引用：`../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/service/WithdrawalOperations.java#L356`） 直接读取该对象的 `status`，只允许 `PENDING` 或 `APPROVED`，然后返回同一个对象。
3. reject（历史引用：`../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/service/WithdrawalOperations.java#L168`） 将这个对象交给 `withdrawalReleaseService.release(withdrawal)`。
4. [release](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/service/WithdrawalReleaseService.java#L18) 直接从它取得客户 ID、提现金额及记录 ID：

```java
@Transactional(propagation = Propagation.MANDATORY)
public void release(WithdrawalBo withdrawal) {
    balanceMovements.apply(
            withdrawal.getCustomerId(),
            LedgerType.WITHDRAWAL_RELEASE,
            withdrawal.getAmount(),
            withdrawal.getId().toString());
}
```

余额变更接收的是客户 ID、账本类型、金额和引用编号，未接收整份 `WithdrawalBo`。最后，`reject` 通过 DAO 的 `transitionStatus` 更新提现状态；该流程没有将数据库记录复制为另一个业务类，也没有将另一个业务类复制回数据库记录。

这段现有实现说明已确认标准允许的类型使用方式。此例并未发现需要删除的重复类；该标准不改变此流程已有的状态校验、数据库锁或事务。

这意味着内部业务处理可以使用带数据库映射标记的类型。是否创建另一份类型，要看它是否表达了不同的业务数据或约束；数据库标记本身不足以说明复制的价值。

这条标准只适用于所属业务内部的处理代码。外部输入与查询输出继续遵循各自标准及现有 Server AGENTS，不因此直接使用持久化记录类；跨业务调用也继续通过拥有者提供的能力完成。

### 5. 字段重复与继承

项目中存在一个有实际使用依据的继承关系：WithdrawalDetailVo（历史引用：`../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/vo/WithdrawalDetailVo.java#L10`） 在提现记录上增加转账尝试列表：

```java
public class WithdrawalDetailVo extends WithdrawalRecordVo {
    private List<TransferAttemptVo> transferAttempts;
}
```

详情仍表达同一条提现记录。getDetail（历史引用：`../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/service/WithdrawalOperations.java#L113`） 会把它传给接收 `WithdrawalRecordVo` 的 `enrichOne`，补入原有支付信息，再设置 `transferAttempts`。这说明继承不仅复用了字段，也有真实调用需要把详情当作一条提现记录处理。

另一个例子中，[WithdrawalAccountDto](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/dto/WithdrawalAccountDto.java#L8) 与 [WithdrawalRecipientDto](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/dto/WithdrawalRecipientDto.java#L6) 都有 `paymentBankId`、`accountHolder`、`accountNumber`，但分别表达：

| 类型                     | 操作                   | 另外需要的输入    |
| ------------------------ | ---------------------- | ----------------- |
| `WithdrawalAccountDto`   | 绑定客户保存的提现账户 | `paymentPassword` |
| `WithdrawalRecipientDto` | 修改某笔提现的收款信息 | `reason`          |

修改某笔提现的收款信息不修改客户保存的提现账户。这两种输入不能仅凭三个重复字段就互相继承，也不自动要求增加公共父类。公共数据组或公共校验若需要独立表达，仍须证明其含义与约束一致，再讨论适合的复用方式。

### 6. 持久化字段与生命周期

项目中的三种记录说明了字段选择的差异：

| 记录 | 当前字段 | 实际用途 |
| --- | --- | --- |
| [NewsBo](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/entity/bo/NewsBo.java#L20) | `id`、`createTime`、`updateTime`、`del` | 新闻本身具有创建、编辑和逻辑删除的过程。 |
| [NewsVariantBo](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/entity/bo/NewsVariantBo.java#L18) | `id`、`newsId`、`locale`、`title`、`body` | 一条新闻的某种语言内容，由新闻编辑流程整体替换，没有独立编辑或逻辑删除的过程。 |
| [CustomerLedgerBo](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/entity/bo/CustomerLedgerBo.java#L24) | 有 `id`、`createTime`，没有 `updateTime`、`del` | 余额变动的追加记录，应用只创建和查询，不提供修改或删除流程。 |

[updateNews](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/service/impl/NewsServiceImpl.java#L99) 在同一事务中更新新闻本身，再执行以下实际代码：

```java
newsVariantDao.delete(Wrappers.<NewsVariantBo>lambdaQuery()
        .eq(NewsVariantBo::getNewsId, id));
saveVariants(id, dto.getVariants());
```

这说明多语言记录随新闻保存被删除并重新插入，而不是独立维护。`NewsVariantBo.id` 用于数据库定位，不代表它具有独立的业务编辑过程。

上述具体字段安排已由 [ADR-0030](../adr/0030-model-content-owned-value-rows-without-independent-lifecycle-fields.md) 和 [ADR-0028](../adr/0028-model-append-only-audit-rows-without-update-or-delete-fields.md) 确定。本轮提炼通用的字段选择标准，不重开这些决定，也不修改表结构或已有业务流程。

### 7. 前端表单与提交数据

Admin 新闻编辑的 [NewsFieldsForm](../../apps/admin/src/views/content/news/modules/form.vue#L39) 包含上传控件需要的文件列表：

```ts
interface NewsFieldsForm {
  coverImageObjectKey: string;
  files: UploadUserFile[];
  id?: string;
  publicationTime: string;
}
```

实际提交使用 [NewsInput](../../apps/admin/src/api/system/content.ts#L81)，字段只有 `coverImageObjectKey`、`publicationTime`、`variants`。[保存代码](../../apps/admin/src/views/content/news/modules/form.vue#L198) 把编辑时间转换为 UTC 时刻，按需上传封面，然后构造提交数据：

```ts
const data = {
  coverImageObjectKey: uploaded?.objectKey ?? values.coverImageObjectKey,
  publicationTime,
  variants: toVariants(),
};
await (values.id ? updateNews(values.id, data) : createNews(data));
```

`files` 留给上传控件；提交的是上传后得到的 Image Object Key。编辑记录的 `id` 用于调用更新地址，不混入新闻正文的提交数据。多语言编辑状态也在保存时转换成提交的数组结构。

此处两种类型存在实际差异，字段提取和转换有明确用途。没有这些差异的页面不需要为“表单”这个名称额外复制输入类型。类型声明或断言不会自动删除对象中的额外属性，提交内容仍由实际构造的数据决定。

## 职责与写法

### 8. 先确定完整职责，再决定类的拆合

这里的 module 指负责一项完整能力的代码，可以由一个类或多个协作的类实现。一个类也可以拥有若干内部方法；文件数本身不是职责划分的依据。

项目中的 [DepositPersistenceService.create](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/service/DepositPersistenceService.java#L32) 在同一事务内创建充值记录和对应的支付交易：

```java
@Transactional
public DepositRecords create(DepositBo deposit, PaymentTransactionBo transaction) {
    Preconditions.checkError(depositRecordService.save(deposit),
            i18nMessageService.get("system.deposit.create.failed"));
    transaction.setRefId(deposit.getId());
    Preconditions.checkError(paymentTransactionService.save(transaction),
            i18nMessageService.get("system.deposit.create.failed"));
    return new DepositRecords(deposit, transaction);
}
```

它统一负责保存顺序、记录关联和事务结果。虽然涉及两种记录，调用方仍通过一次调用获得成对创建的结果，而不分别保存并自行处理关联与回滚。

[DepositService.initiate](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/service/DepositService.java#L128) 则负责发起充值的整体过程：[persistNewRecords](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/service/DepositService.java#L223) 调用上述创建方法；随后调用 Provider 的 `initiateCollection`；拿到结果后再调用 `completeInitiation` 保存。当前入口没有外层事务，Provider 请求发生在这些数据库事务调用之外。

这个例子说明需要保留的具体分工：成对保存本地记录，与编排外部支付发起。它不预先确认现有类名、类数量或全部方法归属；后续重构若调整位置，仍须保持这两个实际责任及现有执行语义。

### 9. 额外封装的价值

项目的 [uploadImage](../../apps/admin/src/composables/use-image-upload.ts#L20) 统一完成图片检查、申请上传地址、上传文件、检查上传结果和确认图片可用。News、Announcement、Banner 表单调用这个函数后，不必各自维护这套步骤。删除它会把这些知识分散回页面，说明这个 module 提供了实际的 leverage。

同一文件此前还存在以下完整函数：

```ts
export function useImageUpload() {
  return { uploadImage, validateImage };
}
```

这个函数没有自己的状态、规则或生命周期处理，只返回两个已经导出的函数。News、Announcement、Banner 表单也直接导入 `uploadImage` 等函数。它没有增加另一项上传能力，已随第 04 项正文图片上传状态重构删除；底层函数继续保留。

代码短也不等于没有价值。[finalizeImageUpload](../../apps/admin/src/api/system/image.ts#L31) 的实现只有一个请求调用：

```ts
export function finalizeImageUpload(objectKey: string) {
  return requestClient.post<ImageApi.Image>('/image/finalize', { objectKey });
}
```

它拥有确认上传所用的地址、HTTP 方法、请求格式和结果类型。这是请求 adapter 的职责，调用者不用重复知道这些协议细节，不能仅因函数短或内部调用另一个函数就删除。

这里采用 deletion test：删除候选封装后，如果调用者需要接管原有规则、顺序或适配工作，它原本就在承担职责；如果只少了一次无职责的间接调用，才有删去的依据。目标是让 interface 提供实际能力并改善 locality，不是统一增减调用层数。

### 10. 工具与共享代码的归属

原 `utils.IdUtils` 已在第 15 项归位为 [PaymentTransactionNumbers](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/PaymentTransactionNumbers.java#L25)，生成方法是：

```java
public static String generate() {
    String timestamp = TRANSACTION_TIME_FORMATTER.format(
            LocalDateTime.ofInstant(Instant.now(), ZoneOffset.UTC));
    return "PT" + timestamp + String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
}
```

同一个类还校验 `PT` 前缀、总长度和时间部分。Deposit、Withdrawal、Payment 的调用都使用同一种 Payment Transaction Number，并没有让它生成或检查任意业务的 ID。因此，生成和校验规则应归属于支付交易号这一业务概念；多处调用不改变这个归属。

[MaskUtils](../../apps/server/fission-core/src/main/java/com/gnilc/fission/utils/MaskUtils.java#L10) 的生产调用目前只出现在 [TeamCustomerServiceImpl](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/service/impl/TeamCustomerServiceImpl.java#L183)，用于遮盖 Team Customer 的昵称和电话号码。当前证据支持由 Team Customer 展示代码拥有这套规则，不支持仅因它是无状态函数就将其视为全应用通用规则。

相反，原 `confirmDrawerClose` 虽然放在 `views/system/components/dirty.ts`，实际已被内容、客户、财务、市场等页面共同使用。第 14 项已将它归位为 [confirmDiscardChanges](../../apps/admin/src/adapter/confirm-discard-changes.ts)，新闻表单现在导入：

```ts
import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
```

它处理的是 Admin 应用中的未保存确认交互，规则不属于 System 业务。适合的归属是应用公共交互代码，而不是某个业务页面内部。它依赖 Element Plus 和 Admin 的本地化能力，这也不构成让 Mobile 依赖它的理由；两个应用继续遵循 [ADR-0013](../adr/0013-keep-mobile-independent-from-admin-application-infrastructure.md) 的独立性决定。

以上例子用于确认归属判断方法；未保存确认的具体迁移已在第 14 项完成，其余例子按各自批次记录。目标是让规则的拥有者可定位，改善 locality，而不是把所有工具集中到一个目录。

### 11. 方法参数表达实际需要

项目中的 [DepositPersistenceService.create](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/service/DepositPersistenceService.java#L32) 接收 `DepositBo` 和 `PaymentTransactionBo`，因为它需要保存这两份新记录。这里传入记录对象有明确用途。

同一类的 [completeInitiation](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/service/DepositPersistenceService.java#L43) 则接收 `DepositRecords records`、`String checkoutUrl`、`String providerTransactionNo`。其中 `records` 是包含一份充值记录和一份支付交易的对象，但该方法对它的读取只有：

```java
PaymentTransactionBo transaction = paymentTransactionService.getByTransactionNo(
        records.getTransaction().getTransactionNo(), true);
```

后续代码根据查出的支付交易重新查询充值记录，并使用数据库当前值。传入的 `records.deposit` 和其余旧交易字段均未参与处理。因此，这个参数真正提供的只是本地支付交易号；在后续实施中应考虑直接表达这个需要，同时保留原有查询、加锁与状态校验。

这不是要求每个方法只接收基本类型，也不是要求传入对象的每一个字段都必须被读取。判断的是方法正在处理这份业务数据，还是只通过它间接取得某个值。既有记录可以继续在所属业务内部使用，无需为了缩减参数范围再复制一套同义类型。

同样，[CustomerBalanceMovementService.apply](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/service/CustomerBalanceMovementService.java#L39) 的四个参数分别是客户 ID、账本类型、金额和业务引用。是否需要组合成对象应依据整体含义与实际使用，不能仅因有四个参数就要求新增类。

参数设计的判断标准已确认，具体方法声明尚未修改。目标是让 interface 准确显示调用方需要提供的信息。

### 12. Java 接口与实现类

这里讨论 Java 的 `interface` 类型。它是表达 module 的 interface 的一种方式，普通类的公开方法也能提供调用入口。

项目中的 [AboutUsVariantService](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/service/AboutUsVariantService.java#L6) 是：

```java
public interface AboutUsVariantService extends IService<AboutUsVariantBo> {
}
```

对应的 [实现类](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/service/impl/AboutUsVariantServiceImpl.java#L9) 也没有新增方法：

```java
@Service
public class AboutUsVariantServiceImpl
        extends ServiceImpl<AboutUsVariantDao, AboutUsVariantBo>
        implements AboutUsVariantService {
}
```

[AboutUsServiceImpl](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/service/impl/AboutUsServiceImpl.java#L44) 使用的是继承的 `lambdaQuery`、`remove`、`saveBatch`；内容校验、整体替换和语言选择仍在调用者中完成。这对声明并未提供更窄的业务契约或多个实际实现，不能仅因其他业务都有同样结构就认为必须保留。后续如何替换仍需保留现有持久化和事务能力。

相对地，[PaymentChannelStrategy](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/PaymentChannelStrategy.java#L28) 已有 NekPay、WatchPay、Suppay、SHPay 的实际实现。[PaymentChannelStrategyRegistry](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/PaymentChannelStrategyRegistry.java#L15) 接收这些实现并按 Provider 选择；充值等调用者通过同一种操作调用不同 Provider。这里存在真实可替换的 adapter，接口有明确用途。

[AboutUsVariantDao](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/dao/AboutUsVariantDao.java#L7) 虽然也没有新增方法，却是带 `@Mapper` 的 MyBatis 映射声明，应按其框架职责判断，不能与普通业务接口一并按“空接口”删除。

这些例子用于确认是否需要单独声明接口的依据，不决定所有现有接口的去留；本轮尚未修改实现。

## 命名

### 13. 持久化记录类的命名

例如 `DepositBo`、`WithdrawalBo`、`NewsBo`、`NewsVariantBo` 保留这一形式。2026-09-08 核对当前 Server 的 `*Bo.java`，均带有 `@TableName`；现有 [Server AGENTS](../../apps/server/AGENTS.md#api-contracts) 也已区分 BO 与 HTTP 输入、输出。这是已有明确用途的约定。

直接使用业务名或统一换成 `Row` 主要改变命名风格，并不减少类型或转换，且需要同步修改完整引用链；本轮选择保留 `Bo`。业务主体词仍按所属 CONTEXT 校准，不因保留后缀而保留不准确的主体名称。

保留 `Bo` 不要求每个业务固定配齐 DTO、VO，也不保留没有独立含义的复制。类型数量和使用范围继续按正式标准中的对应条目已确认标准决定。

### 14. 后缀的职责含义

数据被数据库查询、经 HTTP 返回或送进前端表格，只是使用过程；这些步骤本身不决定需要一个新的 `Row` 类型。输入与对外结果的后缀按下方已确认约定使用；内部数据和页面编辑类型的命名继续逐项讨论，不能把尚未确认的后缀当成新的全项目模板。

### 15. 方案 B：前后端契约对齐与用途命名

2026-09-09 确认采用方案 B。正式要求由 [标准第 15 条](standards.md#15-前后端业务接口数据的命名) 拥有：Server 保留职责后缀，前端使用命名空间或请求文件的业务上下文与用途名。这里记录实际例子、理由及本次落实范围。

**概览查询：同一份请求，两个语言各自表达。**

Server 的 [StatisticsOverviewQueryDto](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/query/StatisticsOverviewQueryDto.java) 包含 `Instant from` 和 `Instant to`。前端的 [StatisticsApi.OverviewQuery](../../apps/admin/src/api/system/statistics.ts) 将这两个字段定义为字符串，并由 [createTodayStatisticsQuery](../../apps/admin/src/views/dashboard/statistics-data.ts) 生成 UTC 时刻。前端真实请求函数为：

```ts
export function getStatisticsOverview(data: StatisticsApi.OverviewQuery) {
  return requestClient.post<StatisticsApi.Overview>(
    '/statistics/overview',
    data,
  );
}
```

`StatisticsApi` 表达所属统计接口，`OverviewQuery` 表达概览查询条件，函数返回位置表达 `Overview` 是概览结果。`Query` 与 `Dto` 不需要在前端重复说明输入职责；查询仍通过 POST JSON 请求体提交。

**概览结果：名称不同，JSON 数据没有多一层。**

```text
SQL 查询 → StatisticsOverviewVo → 同一份 JSON → StatisticsApi.Overview
```

[StatisticsOverviewVo](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/model/StatisticsOverviewVo.java) 仍是 SQL 和响应共用的 Java 结果。前端直接以 `Overview` 描述收到的数据，不建立 `OverviewVo → Overview` 的运行时转换或兼容别名。`todayDepositAmount` 仍为精确金额字符串，`currentOnlineCustomerCount` 仍按既有协议传字符串；改的是类型名称，字段和数据含义保持。

**区间结果：靠实际内容区分范围类型。**

| 前端类型 | 实际内容 | 可见使用位置 |
| --- | --- | --- |
| `StatisticsApi.RangeQuery` | `from`、`to`、`granularity`、`timezone` | 提交区间统计查询 |
| `StatisticsApi.Range` | `summary`、`points` | `getStatisticsRange` 的返回值，以及页面的 `rangeResult` |
| `StatisticsDateTimeRange` | 两个日期时间字符串组成的范围 | 日期控件与范围准备函数 |

在这些使用处，名字和上下文能够区分查询条件、统计结果与日期编辑值。因此本次保留 `Range`，不因删去 `Vo` 再强制换成更长的名称。若以后实际移动到缺乏这些上下文的位置，再依第 18 条复核。

**其他操作输入：用途名继续保留。**

[CustomerApi.BalanceAdjustmentInput](../../apps/admin/src/api/system/customer.ts) 表达目标客户编号和调整金额；[NewsInput](../../apps/admin/src/api/system/content.ts) 表达新闻请求允许提交的字段。前者依靠命名空间提供 Customer 上下文，后者独立导出时由 `News` 提供业务信息。本次没有修改这些类型，也没有为适配统计命名而引入新命名空间。

这两个名称中的 `Input` 都准确表达操作输入。是否省略这个词，需要另看完整名称和调用上下文；它不是所有输入类型必须添加的后缀，也不因可能冗余就一律删除。`NewsInput` 与含阅读次数、创建时间等字段的 `ContentApi.News` 各有用途，类型是否独立不能仅由后缀决定。

**本次落实。**

前端统计的两项输入使用 `OverviewQuery`、`RangeQuery`，四项结果使用 `Overview`、`Range`、`RangeSummary`、`TrendPoint`。三个 Admin 生产文件与 `af3b50c8` 的原有内容逐字一致；Server 的 Dto／Vo 文件、XML 映射和已恢复图片夹具保持当前实现。本次只调整统计消费者，不扩大到 News、Referral Tier 或 Mobile 的后续候选。

### 16. 前端编辑字段的命名

[Referral Tier 页面](../../apps/admin/src/views/finance/referral-tier/index.vue) 原先用 `ReferralTierRow` 把响应中的字符串 `rate`、`threshold` 改成可编辑数字，保存时再把 rate 转回字符串。第 08 项确认两个字段本来就是数值，并将 Server、JSON 与前端类型贯通；页面编辑值与请求输入不再有实际差异，因此删除 `ReferralTierRow`，直接复用 `SettingApi.ReferralTierRule`。这里不需要把旧类型机械改名为 `ReferralTierRuleFormValues`。

[NewsFieldsForm](../../apps/admin/src/views/content/news/modules/form.vue#L34) 则包含图片上传控件的 `files` 和日期输入值，可按本条命名为 `NewsFormValues`。它在保存时才提取并转换为请求代码拥有的 `NewsInput`：上传文件转成 `coverImageObjectKey`，日期编辑值转成 UTC `publicationTime`，另加入 `variants`。该类型改名仍属于后续新闻重构；第 04 项只把正文图片上传状态移入 `bodyImages`，`saved` 和该上传状态仍是流程状态，不属于编辑字段类型。

本条职责后缀已确认，具体类型的必要性和名称在实施复评时一并落实。纯展示或接口数据进入表格时，继续复用按第 15 条命名的接口结果类型；编辑字段与请求输入相同时直接复用已有输入类型，不因显示或编辑在页面里就增加同义 `FormValues`。News 的编辑值仍有实际文件与时间含义差异，保留其独立命名目标。

**Input 与表单的关系。**

表单最终交给业务操作处理的数据适合命名为 `XxxInput`。如果编辑值与操作输入没有字段、含义或约束上的差异，表单本身也可以直接复用该输入类型；不能仅凭“正在编辑”和“准备提交”两个阶段就新增两份同义类型。

新闻选择新图片时的现有保存过程说明了需要独立编辑类型的实际原因：

```text
NewsFieldsForm（规范目标：NewsFormValues）
  → 上传 files 中选中的文件，取得 coverImageObjectKey
  → 将本地 publicationTime 转换为 UTC
  → 组合语言内容 variants，形成 NewsInput
  → 调用 createNews 或 updateNews
```

这里的类型区别来自文件与对象键、本地时间与 UTC 时间等真实差异。`saved` 与 `bodyImages` 管理的上传状态继续单独存在，不归入提交输入。此例解释命名与复用规则；第 04 项没有执行该类型改名。

### 17. 内部辅助类型的命名

项目中的 [StatisticsBucket](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/dao/StatisticsBucket.java#L8) 保存一个统计时间分桶的查询边界：

```java
@Value
public class StatisticsBucket {
    int index;
    Instant bucketStart;
    Instant from;
    Instant to;
    boolean endInclusive;
}
```

[StatisticsService](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/service/StatisticsService.java#L66) 先计算分桶，再把它们交给 DAO 查询趋势。它不是持久化记录、HTTP 请求输入或响应结果；直接用 `StatisticsBucket` 表达内容即可，不需要再叫 `StatisticsBucketBo`、`StatisticsBucketDto` 或 `StatisticsBucketVo`。

另一个实际类型 [CollectionInitiationResult](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/collection/CollectionInitiationResult.java#L8) 是：

```java
@Value
public class CollectionInitiationResult {
    URI checkoutUrl;
    String providerTransactionNo;
}
```

它表达 Payment Provider 的 Collection Initiation Result，由支付渠道实现返回给充值处理代码。[DepositService](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/service/DepositService.java#L148) 使用其渠道交易号与收银台地址保存发起结果，随后另外形成包含本地交易号和充值状态的 `DepositInitiateVo`。两者表达的结果不同；这里的 `Result` 是完整业务名称的一部分，不是把对外输出改叫另一种泛化结果类。

[ProviderCallbackRequestSnapshot](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/callback/ProviderCallbackRequestSnapshot.java#L32) 同样明确说明它保存的是 Provider Callback 请求的快照。它的存在来自实际的请求捕获用途，不要求其他业务为了形式统一也创建 Snapshot。

本条不新增内部输入层或内部输出层。只有先通过类型必要性判断的结构才需要命名，前端内部辅助类型也按同样原则判断。

### 18. 名称与上下文共同表达语义

这里的上下文是维护者在正常阅读和调用时可以获得的信息，不是作者未表达的约定。它可以帮助省略重复词，但不能为名称与可见契约相矛盾提供理由。Server 的 `Bo`、`Dto`、`Vo`，以及前端的用途命名、`FormValues` 约定分别在各自适用范围内继续生效。

| 判断场景 | 命名要求 |
| --- | --- |
| 所属 module、类型和调用场景已明确对象与范围 | 名称表达该上下文中的业务意图或行为范围即可，不强制补齐所有限定词。 |
| 名称表达主要业务能力，内部同时完成该能力所需的步骤 | 不把每个步骤和附带处理都拼进名称；必要的行为约束在 interface 说明中保留。 |
| 上下文仍不足以区分有业务意义的事实、状态或动作 | 名称需要更精确，使调用预期与实际契约一致。 |
| 代码移到更宽的共享位置，或实际调用范围发生变化 | 在新的上下文中重新评估名称，不机械保留或机械加长。 |

[isReferralTier](../../apps/mobile/src/views/team/referral-tier/model.ts#L47) 在等级详情页面的局部模型中判断 `gold`、`platinum`、`diamond`；[调用位置](../../apps/mobile/src/views/team/referral-tier/desc/index.vue#L38) 是读取该页面的 `route.query.tier`。当前业务场景已经限定了它需要判断的等级范围，这个名称可以合理保留。不能仅因整个业务领域还存在 regular，就要求它改成 `isManagedReferralTierRouteValue`；如果它实际被用于全域等级判断或迁到失去当前上下文的公共位置，再核对名称与范围。

[getUserInfo](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/service/impl/CustomerServiceImpl.java#L235) 位于 Customer 业务代码中，返回 `CustomerInfoVo`，通过当前身份取得 Customer。当前场景能说明“用户”与“当前”的含义，因此名称可以合理保留，不强制改成 `getCurrentCustomerInfo`。Online Presence 续期、无当前 Customer 时返回空值等原有行为仍属于接口约束，不要求逐项进入方法名。

[公告确认处理](../../apps/mobile/src/views/home/index.vue#L97) 则提供了需要检查事实精度的例子：

```ts
function onAnnouncementAcknowledged() {
  const activeQueueItem = announcement.value;
  if (!activeQueueItem) return;
  homeStore.markAnnouncementShown(activeQueueItem.id);
  announcementQueue.value = announcementQueue.value.slice(1);
  announcementOpen.value = announcementQueue.value.length > 0;
}
```

[Home Store](../../apps/mobile/src/stores/home.ts#L3) 在确认后才把 ID 写入 `shownAnnouncementIds`。评估时应检查“已显示”和“已确认”在这条调用链中是否仍可能被误认为同一事实；若会造成误解，可用 `acknowledgedAnnouncementIds`、`markAnnouncementAcknowledged`、`isAnnouncementAcknowledged` 表达确认。该例的判断依据是实际事实差异及调用上下文，而不是较长名称本身更正确。确认和关闭行为以及 runtime 生命周期继续遵循 [ADR-0031](../adr/0031-present-applicable-announcements-as-a-runtime-queue.md)。

本条替代“名称必须独立完整描述具体实现”的判断方式，不维护一份特殊名称豁免名单。具体改名要有结合上下文的消歧依据；HTTP 路径、JSON 字段等协议名称的迁移范围另行核对。本轮尚未修改代码。

## 交付与验收

### 19. 以 feature 的完整可用和语义一致为交付单位

修改接口路径时，同步处理受影响的前端请求、Server 路由、权限与验证；修改业务字段时，核对相关类型、读写逻辑、映射与使用方；仅修改内部函数名时，更新定义、导入、调用等实际引用。具体执行说明见本节下方。

### 20. 重构完成的三项门槛

| 门槛 | 要回答的问题 | 需要的证据 |
| --- | --- | --- |
| 业务保持 | 原来可以完成的操作、输入约束、数据与访问能力是否仍然成立？ | 与本次变化对应的已有契约和验证；明确选定的名称迁移按正式标准的 feature 交付要求完成。 |
| 设计目标达成 | 本次明确要解决的命名、职责或重复问题，实际解决了吗？ | 对照已确认标准给出前后差异，例如消除命名歧义、统一职责命名、删除重复定义或复制步骤、减少调用方需要掌握的内部知识。 |
| 改动完整 | 是否仍有受影响的有效引用、调用链或验证尚未处理？ | 受影响范围已处理完整，必要检查通过；局限和未覆盖部分明确记录，不把半条链当作已完成。 |

每次先说明本次要取得哪种设计成果，不要求一次改动同时改善所有结构维度。纯命名重构可以以符合已确认职责约定或消除实际歧义为成果；仅让名字更长、更具体，不自动构成收益。重构涉及的其他方面不能出现无依据的退步。

用当前代码说明验收的区别：

- 统计读模型合并可以明确指出三组重复表示和逐项复制已消失，因而有结构收益证据；最终仍需对齐已确认命名并验证选定交付版本的查询、输出等契约，不能把该局部收益等同于全部验收通过。
- 将原 Deposit 方法搬进一个类，只能证明代码位置变化；还需说明职责、定位或调用负担怎样改善。测试通过能支持业务保持，不能单独证明这个结构调整更合适。
- `isReferralTier`、`getUserInfo` 在当前上下文中合理，可以得到“保留现有名称”的评审结论。无需为产生改动或凑改名数量而重命名。

下表是按实际改动选取证据的对照，不要求每个 feature 都新增一套测试或在所有维度产生变化。

| 结果标准 | 验收证据 | 未达标信号 |
| --- | --- | --- |
| 名称准确 | 说明名称与可见上下文共同表达的含义；需要改名时列出旧名→新名及实际消歧收益，并检查完整引用链。 | 把更长、更具体直接视为更正确；或名称与上下文仍不能区分实际职责、事实或范围；迁移后存在残留引用。 |
| 归属清楚 | 给现有规则或状态标记唯一拥有者；画出当前调用链，说明为何位于此处及其生命周期。 | 规则仍散落在页面、工具或多个实现；为了集中把独立生命周期绑在一起。 |
| 重复知识减少 | 明确列出消失的字段定义、无语义复制、重复校验／状态规则／同步点，并检查未转移到其他调用者。 | 只减少文件或行数；复制逻辑仍在；所谓共享多出 kind 分派与无关字段。 |
| interface 负担减少或明确 | 比较真实调用方的步骤、必需参数、排序约束、类型转换及内部知识；组织型改名只声明可证明的导航收益。 | 新 facade 仍暴露原步骤；调用方增加配置或内部标记。 |
| 业务与协议保持 | 对受影响的身份来源、目标范围、权限 target、字段与 JSON 格式、错误、金额、时间、事务／幂等进行定向验证。 | 只有编译或路由字符串对比；测试替身制造被宣称验证的业务结论。 |
| 交付完整 | 静态检查与拥有者测试按变更比例通过；清理旧入口、别名及生成噪声；记录未覆盖事项。 | 把测试总数或覆盖率当架构证明；迁移停在半条链；引入无需求的兼容层。 |

每个批次只需一份紧凑验收记录：当前摩擦与证据 → 目标职责／命名 → 明确不变的契约 → 预期消失的复杂度 → 实际前后差异 → 验证结果与限制。它是此次交付说明，不再创建另一套永久规范文件。

已有权威测试优先。类型／方法改名主要靠编译、类型检查与引用检查；SQL／序列化／事务／状态拥有者发生变化时，复用相应真实 seam 的测试。对没有行为变化的文档草案，仅校验结构、链接与事实，不运行应用测试。

## 改名执行与验收的具体案例

本节说明改名怎样才算执行完整，沿用根 [AGENTS.md 的替换与清理要求](../../AGENTS.md#replacement-and-cleanup)，不另作一项命名偏好决策。目标有两个：避免遗漏引用使现有调用失效；避免仅调整内部名称时，无理由地扩大为对外协议或存储结构迁移。名字本身是否需要调整，仍按正式标准中的对应条目的上下文标准判断。

以当前充值列表查询为例，[前端函数](../../apps/admin/src/api/system/finance.ts#L452) 的实际代码是：

```ts
export function getAdminDepositPage(data: FinanceApi.DepositQuery) {
  return requestClient.post<PageResult<FinanceApi.Deposit>>(
    '/deposit-admin/page',
    data,
  );
}
```

`getAdminDepositPage` 是代码中的调用名称，`/deposit-admin/page` 是真正发往 Server 的地址。函数名本身不会作为请求地址发送给 Server。

**只改函数名的情形。** 假设后续决定将函数命名为 `searchDeposits`，但保留请求地址。需要更新 [页面中的导入和调用](../../apps/admin/src/views/finance/deposit/index.vue#L69) 以及相关代码引用；发送的仍是原来的 POST 请求，因此这次内部改名不要求迁移 Server 路由和权限目标。

**修改接口地址的情形。** 假设另一次职责评估决定把地址改为 `/deposit/search`。如果只改 Server 的映射，页面仍向旧地址发送请求，就无法调用新的处理方法。即使前后端都改了地址，权限和角色定义仍需迁到对应的新访问目标，才能保持原有访问能力。这些字符串分属不同文件，编译通过不等于请求和授权仍然连通。

这里的 `searchDeposits` 和 `/deposit/search` 仅用于说明两种改动的不同范围，不是已经选定的改名目标。当前实际引用链如下：

| 位置 | 实际引用 |
| --- | --- |
| [DepositController](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/controller/DepositController.java) | 合并后由方法上的 `@PostMapping("/deposit-admin/page")` 声明同一个地址 |
| [Admin 请求函数](../../apps/admin/src/api/system/finance.ts#L452) | 向 `/deposit-admin/page` 发送 POST 请求 |
| [权限定义](../../apps/server/deploy/sql/17_customer_finance_permissions.sql#L50) | `POST:/deposit-admin/page` |
| [角色授权](../../apps/server/deploy/sql/21_admin_capability_roles.sql#L153) | 为拥有相应职责的角色授权该访问目标 |
| [角色目录验收数据](../../apps/server/fission-core/src/test/resources/sql/fixture/admin_capability_role_expected_catalog.txt#L252) | 明确列出同一个访问目标 |

仅调整 Controller 类名，不改变这里声明的路径；若后续决定修改这个路径，则要同步迁移请求调用、访问目标和授权定义，并沿真实 HTTP 与授权路径验证。编译通过不足以证明这条字符串引用链已完整处理。涉及访问目标时继续按 [Role Design](../role/role-design.md) 核对拥有者，不借改名扩大或缩小原有授权。

字段还可能通过内部字符串绑定被使用。例如 [ProductVo](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/vo/ProductVo.java#L20) 的实际代码：

```java
private String image;
@ObjectKeyToUrl("image")
private String imageUrl;
```

如果后续选定修改 `image` 字段名，需要一并核对这个注解引用，以及 [Admin](../../apps/admin/src/api/system/market.ts#L25)、[Mobile](../../apps/mobile/src/api/core/market.ts#L25) 的契约定义和实际使用。是否连同 [数据库中的 image 列](../../apps/server/deploy/sql/19_market.sql#L37) 改名，是需要明确的存储迁移范围；不能靠只修改 Java 字段或初始化 SQL 代替完整迁移。本例只展示需要检查的引用，不预先认定 `image` 必须改名。

命名一致性关注含义与职责，允许已有格式映射，例如 Java 的 `createTime` 与 SQL 的 `create_time`。确有存量结构或存量引用需要迁移时，应列明旧值、新值及处理方式；历史记录或历史验收数据按其实际用途处理，不做无差别的旧字符串替换。

以上路径、字段和表结构均未修改；它们仍在本轮重构的可评估范围内。是否改名按已确认的上下文标准判断，确定需要改名的部分再完整落实。

## 现有改动的复评线索

以下案例来自 2026-09-07 的代码审视，包含当时尚未提交的改动，作为讨论证据保留。目标描述尚不是已选定的类拆分、文件树或方法 interface；Strong 表示案例证据足以支持讨论，不表示实施方案已经确认。

### 统计共用读模型 · Strong

当前：相同读取事实分 BO／VO → 三组逐项复制 → 同一字段多处维护。

目标：一份读取定义 → 在线数量仍由原拥有者补充 → SQL 与 JSON 契约独立验证。

事实：已提交的统计重构删除了三组同义表示和复制；SQL 直接返回读模型，序列化约束保留。

标准落点：适合作为类型标准的正例：用相同语义、无独立写生命周期和可见性差异解释共用条件。不能推广为所有实体直接输出。

locality：同一统计字段不再跨 BO／VO 同步；leverage：调用方直接使用完整读取结果；depth：无语义转换消失。

- [apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/dao/StatisticsDao.java:15](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/dao/StatisticsDao.java#L15)
- [apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/service/StatisticsService.java:45](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/service/StatisticsService.java#L45)

### Deposit 合并的价值需要重新证明 · Strong

当前：以同一业务名称为合并依据 → 旧流程追加至同一类 → 依赖从 11 个变为 14 个。

目标：先说明 Deposit 的责任范围 → 定位原有规则与事务拥有者 → 只认领有证据的结构成果。

事实：当前未提交改动把搜索、支付详情和完成方法移入 DepositService；没有因此消除原流程的调用步骤。

标准落点：暂不认定它是更好的或更坏的最终结构。按职责、调用知识和现有一致性机制复评；不因 14 个依赖就要求拆分，也不因删了一个类就判定成功。

locality 与 leverage 尚需证据；depth 不能从文件减少推导；真实 Payment Application seam 保留。

- [apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/service/DepositService.java:78](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/service/DepositService.java#L78)
- [apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/service/DepositService.java:443](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/service/DepositService.java#L443)

### WithdrawalOperations 需结合上下文复评 · Strong

当前：Administration 换成 Operations → 查询和变更流程基本原样 → 需要结合所属 module 与实际调用判断职责表达。

目标：先描述相邻 module 各自职责 → 保留用户确认的读写组合 → 再依据真实责任确定名字。

事实：旧新实现经类型与方法名映射后只剩 import 排序；WithdrawalService 本身也含 submit 等 operation。

标准落点：当前名称保留为复评项。纯替换后缀不能证明深度收益，是否需要再次改名则要结合上下文判断；不重新提出 Queries／Operations 拆分，也不预设要把所有 Withdrawal 文件压进一个类。

interface 必须说明真实责任差异；命名校正先改善 locality，未证明的 depth 不宣称。

- apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/service/WithdrawalOperations.java:97（历史引用：`../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/service/WithdrawalOperations.java#L97`）
- [apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/service/WithdrawalService.java:76](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/service/WithdrawalService.java#L76)

### Admin：共享同一上传知识，保留独立设置规则 · Strong

当前：News／Announcement 复制上传状态门禁 → Work／Withdrawal 混在一种表单 state → 以相似代码为共享依据。

目标：相同上传状态知识有一个拥有者 → 不同 Setting 保持各自规则 → 共享机制按真实相同性判断。

事实：两个正文表单重复上传计数、失败恢复和保存门禁；另一处四类 Setting 的统一 state 则混合了不同契约。

标准落点：同一工作流知识可以收拢；“都有星期和时区”不足以统一 Work 与 Withdrawal。以既有表单失败恢复和 Work 独立性测试校准结果，暂不指定新抽象。

locality：同一门禁只维护一次；leverage：页面不再排序共享机制；seam 保留独立业务规则。

- [apps/admin/src/views/content/news/modules/form.vue:57](../../apps/admin/src/views/content/news/modules/form.vue#L57)
- [apps/admin/src/views/content/announcement/modules/form.vue:72](../../apps/admin/src/views/content/announcement/modules/form.vue#L72)
- [apps/admin/src/views/setting/withdrawal/index.vue:37](../../apps/admin/src/views/setting/withdrawal/index.vue#L37)
- [apps/admin/src/views/setting/work/index.vue:29](../../apps/admin/src/views/setting/work/index.vue#L29)

### Mobile：结合上下文识别集合与生命周期 · Strong

当前：公告 ID 在确认后记录 → HomeStore 持有 runtime 确认集合 → 详情页的 ReferralTier 表达三种可选等级。

目标：结合上下文判断状态名称的事实精度 → 队列与确认集合保留各自寿命 → 调用者能理解所在场景的等级范围。

事实：公告 ID 在确认后记录；当前展示队列属于一次加载，确认记录属于应用 runtime。另一个 ReferralTier 类型仅含 gold／platinum／diamond，而领域完整集合还含 regular。

标准落点：三值与四值的集合差异是事实，但不能脱离详情页上下文据此强制改名；当前 isReferralTier 可以合理保留。公告命名是否需要校正同样由事实精度及上下文决定。验证仍覆盖队列顺序、运行期行为、三种详情与四级进度，不强制合并不同集合。

locality：按事实和生命周期归属；leverage：使用方能由名称和上下文理解范围；depth 不靠增加 helper 制造。

- [apps/mobile/src/stores/home.ts:3](../../apps/mobile/src/stores/home.ts#L3)
- [apps/mobile/src/views/home/index.vue:82](../../apps/mobile/src/views/home/index.vue#L82)
- [apps/mobile/src/views/team/referral-tier/model.ts:5](../../apps/mobile/src/views/team/referral-tier/model.ts#L5)

以上校准遵循既有 ADR：身份区分 0014、前端独立性 0013、图片 0019、输入原文 0022、内容生命周期 0030、公告 runtime 0031、支付事实 0035、统计口径 0038、角色划分 0040。没有借此次草案重开这些业务决策。

## 当前 Row 用法的复评线索

本次核对当前分支的生产类型声明，保留以下仍需后续判断的具体用法。Referral Tier 的 `Row` 已在第 08 项因传输与编辑类型统一而删除。

| 当前类型 | 实际用途 | 后续判断方向 |
| --- | --- | --- |
| [I18nMessageTableRow](../../apps/admin/src/views/system/i18n-message/index.vue#L28) | 在接口的 `MessageItem` 上增加 `rowKey`；其值直接复制 `messageKey`。 | 先评估表格直接以 `messageKey` 为键、复用原接口类型，避免只给重复类型更换后缀。 |
| [PaymentBankImportRowDto](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/entity/dto/PaymentBankImportRowDto.java#L6) | `PaymentBankImportDto.banks` 中的一项导入输入，包含 `name`、`bankCode`。 | 它是导入输入，不是持久化记录或对外输出；按输入类型的命名标准单独检查，不能归入统一的存储 Row。 |

`I18nMessageTableRow` 的实际定义是：

```ts
interface I18nMessageTableRow extends I18nMessageApi.MessageItem {
  rowKey: string;
}
```

其 [数据构造](../../apps/admin/src/views/system/i18n-message/index.vue#L56) 直接将 `messageKey` 赋给 `rowKey`，表格再用 `rowKey` 作为键。这没有增加新的业务事实，是应优先复评类型必要性的实例。

前端模板中的局部 `row` 变量、表格框架属性和业务类型后缀分别按其实际含义判断，不做字符串级统一替换。测试辅助类型也不作为生产业务类型的命名依据。

## Team 读模型实施记录

2026-09-09 在提交 `cc47a006` 之后选择总纲第 01 项实施。目标是让 Team 的两条纯查询分别由 SQL 与现有响应共用一份结果，删除只承担字段复制的中间表示；不合并两种业务含义不同的响应，也不改变 HTTP、权限或前端契约。

- `TeamOverviewCounts` 已删除；`TeamCustomerDao.selectOverview` 直接返回 `TeamOverviewVo`。Team module 继续补入当前 Customer、Referral Level Setting 和 Referral Tier Progression 数据。
- `CustomerTeamCounts` 已删除；`TeamCustomerDao.selectCustomerTeamInfo` 直接返回 `CustomerTeamInfoVo`。`qualifiedCount` 继续来自 Customer 记录，`directRegistrationCount` 继续由查询得到的 `level1TeamCount` 补出。
- `TeamOverviewDto` 已按查询用途改为 `TeamOverviewQueryDto`；JSON 字段 `timezoneOffsetMinutes` 及固定偏移日界算法保持。
- 批量 `customerId/count` 投影 `CustomerDirectRegistrationCount` 有独立的查询结果职责，类型继续保留并移至 `customer/dao`，没有改成 `Bo`、`Vo` 或 `Row`。
- 两段 SQL 的条件、计算及列别名保持；计数和金额零值继续由 `COUNT`／`COALESCE` 保证。`TeamOverviewVo` 上的金额序列化标记保持，佣金率格式化仍保留其已有空值处理。

本批新增一个 Team module 场景，让 Customer 的 `qualifiedCount = 3`、查询结果的 `level1TeamCount = 9`，验证输出分别保留 `3` 与 `9`，从而防止两个来源在收拢结果时被混淆。该测试由真实 Team implementation 组合 Customer 与 DAO 提供的事实，未让 mock 生成最终业务结论。

验证结果：

- `TeamCustomerServiceTest` 与 `TeamCustomerControllerTest`：11 项通过。
- 本次 Maven reactor 快速测试：813 项通过（fission-core 及其依赖模块）。
- `TeamCustomerMapperIT`、`TeamApiIT`、`CustomerManagementApiIT`：真实 MySQL／HTTP 共 21 项通过。
- `pnpm format` 与 `pnpm lint` 通过。

本批实现与验证已完成，提交记录以 Git 历史为准。Controller／Service 的职责拆合、业务类名中的客户端标签以及 Team 列表脱敏代码的归属不属于这两条读模型收拢的实际影响链，继续按总纲其他候选独立复评。

## News 纯列表实施记录

Team 批次已于 2026-09-09 本地提交为 `e76c5f6e`，未推送；News 批次基于该提交继续实施。

- `NewsDao.selectNewsPage` 直接返回 `IPage<NewsVo>`，避免与 MyBatis-Plus 自带的 `selectPage` statement 冲突；XML 仅调整 statement 名和结果类型，原 SQL 保持。
- `getNewsPage` 按现有查询批量加载语言内容，保留 `ContentLocale` 排序和富文本呈现，在已有结果上填入 `variants`。删除 `toAdminVo` 及其 `BeanUtils` 依赖，不再构造仅供字段复制的 `NewsBo` 列表。
- `NewsPageDto` 按查询用途改为 `NewsQueryDto`；字段与分页约束保持。前端已有 `ContentApi.NewsQuery`，不另造同义类型。
- `NewsBo`、`NewsSummaryVo`、`NewsDetailVo` 的真实职责继续保留；本批没有修改创建、修改、启停、删除、启用新闻列表、阅读计数或编辑表单。

验证依据是两条不同的真实链：`NewsMapperIT` 证明 SQL 对 `NewsVo` 的基础字段映射与总数；现有 `ContentApiIT` 新闻场景证明分页 JSON、封面对象键与地址、发布时间、可空更新时间、语言顺序及富文本输出。新增的是这些现有场景中的断言，没有另建返回同一实例的测试。

验证结果：

- `pnpm format`、`pnpm lint` 通过。
- 本次 Maven reactor 快速测试 813 项通过，包含真实 `NewsServiceImpl` 的非法发布时间范围验证。
- `NewsMapperIT` 1 项和 `ContentApiIT` 14 项，共 15 项 MySQL／HTTP 集成验证通过。新闻场景包含列表图片与时间输出、语言内容呈现，以及后续阅读计数；其他内容场景提供同一应用接线的回归证据。
- SQL 经查询名称与 `resultType` 映射后与基线逐字一致；查询 DTO 的字段、继承与注解保持；有效源码中没有旧 News 查询类型或方法引用，Admin／Mobile 没有代码变更。
- 标准与需求两个方向的静态复核均通过。新增断言用于本次重构的契约验证，不声称修复了原有业务缺陷。

实际运行命令：

```sh
env 'api.version=1.40' mvn -f apps/server/pom.xml --batch-mode --no-transfer-progress -pl fission-core -am clean verify -Dit.test=NewsMapperIT,ContentApiIT -Dfailsafe.failIfNoSpecifiedTests=false
```

本批实现与验证已完成，提交记录以 Git 历史为准；未推送。没有运行前端或全栈浏览器 E2E，当前变更的 SQL、业务和 HTTP 契约由上述 Server 验证覆盖。

## 业务类名与 feature 高内聚 · 第 03 项实施记录

基线为 News 交付提交 `f04a4260`。用户确认合并同一 feature 的入口、撤回 `Current` 类方案，并确认结果／查询类型按完整、摘要与详情命名。本批已据此完成实施与验证，提交记录以 Git 历史为准。

### 为什么这次要先恢复高内聚

此前的草案优先保留已拆出的类，再用 `CurrentCustomer`、`SelfService`、`DepositCompletion`、`WithdrawalProcessing` 给它们补名称。这没有先证明这些类是否代表独立职责。当前身份、显式选择对象、权限不同或操作处于不同阶段，说明操作契约不同，不能单独证明它们需要属于不同的业务入口。

Deposit 的发起、查询、继续付款与人工确认收款都围绕同一充值业务；Withdrawal 的提交、查询、审批、转账和终止也共同描述同一提现生命周期。将这些能力按调用者拆开，并没有消除它们对业务状态、数据含义和执行顺序的依赖，只把理解完整 feature 所需的代码分散到多个入口。

高内聚与低耦合并非必然冲突。第 8 条要求先确定完整职责：相关业务知识集中在所属 feature；再按第 9、10 条，把有真实独立约束的协作实现放在适当位置。这里关心的是外部变化是否经由明确契约被隔离、调用者是否必须拼装内部步骤，不以类的依赖数量或文件数量衡量耦合。

### 已完成的入口和编排收拢

| feature | 本批结果 |
| --- | --- |
| Customer | `CustomerAdministrationController` 合入 `CustomerController`，注册、会话、资料及选定 Customer 的专用操作归同一入口。 |
| Customer Team | 原两类合为 `CustomerTeamController`，团队概览、资料与成员查询集中。 |
| Customer Ledger | `AdminLedgerController` 合入 `CustomerLedgerController`；`CustomerLedgerQueryService` 继续拥有两种查询契约。 |
| Deposit | `DepositOperationController` 合入 `DepositController`；`DepositAdministrationService` 的既有编排合入 `DepositService`。 |
| Withdrawal | `WithdrawalOperationController` 合入 `WithdrawalController`；`WithdrawalAdministrationService` 的查询和变更组合合入 `WithdrawalService`。 |
| 独立业务对象 | 金额选项入口改为 `DepositAmountOptionController`；指定 Customer 的等级操作改为 `CustomerReferralTierController`，仍与等级规则配置区分。 |

没有创建 Current、SelfService、Completion 或 Processing 替代类，也没有保留旧类作为转发外壳。完整读取使用 `getPage`／`getDetail`，精简读取使用 `getSummaryPage`／`getSummary`；精简读取的可信当前 Customer 约束继续由真实业务代码执行。

五组合并入口的 51 个 HTTP 方法／路径逐项对照保持；涉及不同原路径前缀的 handler 使用各自完整原路径，没有为所有方法配置多个类级前缀。既有 DTO、权限与字段裁剪各自保持，不因为类合并就接受更宽的输入或返回更多内部信息。

### 高内聚不要求把所有实现塞进一个类

| 现有协作实现 | 为什么继续保留 |
| --- | --- |
| `DepositPersistenceService` | 创建记录、写回发起结果等操作需要独立的短事务；Provider 调用发生在这些事务之间。 |
| `WithdrawalTransferInitiationExecutor` | 拥有防并发锁、事务外 Provider 调用、错误分类及 finally 解锁。 |
| `WithdrawalTransferService` | 拥有 Transfer Attempt 的事务及状态迁移，被回调与提现编排共同使用。 |
| `PaymentSubTransactionApplication` | 将人工确认和 Provider 回调统一到同一支付事实应用，保证金额、账本和奖励的一致性。 |
| `WithdrawalReleaseService` | 保持已有 `MANDATORY` 事务参与要求，释放余额及账本证据仍依附于调用方事务。 |

这些实现提供真实的协作与验证入口（seam），部分接入 Provider 或存储 adapter。把它们简单变成同类私有方法，会改变 Spring 事务代理的执行方式，或者把锁与协议细节重新推给调用者。因此本批只收拢业务入口与应用编排，保留这些机制；Withdrawal 各方法原有 `@Transactional`／`Propagation.NEVER` 原样保留，没有添加类级统一事务。

这对应三个具体成果：locality 是同一 feature 的入口和编排集中；leverage 是调用者使用完整业务操作而不依赖客户端分组；depth 来自原有事务、锁与支付规则继续被封装，而不是来自删除类的数量。

### 已确认的数据契约命名

完整结果采用 `DepositVo`、`WithdrawalVo`、`CustomerLedgerVo`；精简结果采用对应 `SummaryVo`；详情采用 `DetailVo`。完整与精简查询分别采用 `QueryDto`、`SummaryQueryDto`。共 14 个类型的字段、注解与继承关系经对照保持，未新增同义层或统一父类。

例如 `DepositSummaryVo` 的 `canContinue` 仍独有；完整 Withdrawal 输出才包含内部处理信息；精简 Ledger 不增加 Customer、ref 或 remark。前端仍沿用各自可见上下文中的方案 B 名称，Admin／Mobile 没有代码变更。真实 Admin 账号、会话、来源枚举和审计字段保留。

### 验证与范围

- 44 项聚焦验证通过，保留原 Controller 的 transport 证据和真实 Service 的决策证据。Withdrawal 测试合入一个 feature 测试文件，用两个嵌套上下文保持原有时钟与消息来源差异。
- Maven reactor 813 项快速测试、12 个相关测试类的 85 项 MySQL／HTTP 集成验证通过，覆盖身份、权限、Team、Deposit、Withdrawal、账本 SQL 和转账事务。
- 新增 `DepositApiIT.manualCompletionUsesAuditedPaymentApplication`，通过真实登录、充值发起、人工确认及数据库断言，验证六位金额、余额、支付事实、审计身份和摘要输出范围。它补充移动编排后的真实接线证据，不宣称修复旧业务缺陷。
- `pnpm format`、`pnpm lint` 通过；标准与需求两个方向的静态复核通过。
- SQL 条件、计算及输出类型的数据契约保持；仅迁移查询标识、结果类型和内部列片段名称。列片段更名后的三个 Mapper 与金额响应复验通过。

主要运行命令：

```sh
env 'api.version=1.40' mvn -f apps/server/pom.xml --batch-mode --no-transfer-progress -pl fission-core -am clean verify -Dit.test=CustomerAuthApiIT,CustomerAccountApiIT,CustomerManagementApiIT,TeamApiIT,DepositApiIT,WithdrawalApiIT,WithdrawalTransferServiceIT,DepositMapperIT,WithdrawalMapperIT,CustomerLedgerMapperIT,AuthorizationApiIT,AdminOperationsSchemaIT -Dfailsafe.failIfNoSpecifiedTests=false
```

本批没有变更 Role、HTTP 契约、数据库结构或业务规则；没有运行前端和全栈浏览器 E2E。提交记录以 Git 历史为准，未推送。

## Content 正文图片上传状态 · 第 04 项实施记录

基线为第 03 项提交 `ba853aa7`。讨论确认：News 与 Announcement 虽然当前语言内容处理相同，但它们是两个不同的 feature，未来规则可以分别变化，因此不抽取语言草稿、校验或提交转换。本批只收拢三处实际相同的正文图片上传状态管理。

### 已确认并实施的职责边界

[useBodyImageUpload](../../apps/admin/src/views/content/body-image-upload.ts) 由 Content 编辑代码拥有，每次调用创建一份独立状态，并完整负责以下规则：

- 生成 Tiptap 使用的图片上传配置，继续调用现有 `uploadImage` 完成图片校验、预签名、PUT 和确认；
- 记录尚未完成的正文图片上传，保存前统一提示并阻止提交；
- 实际上传失败后阻止提交，后续一次成功上传恢复提交；错误继续向 Tiptap 传播；
- `onUploadError` 继续只显示提示，不将 Tiptap 的文件预检查错误升级为持续失败状态；
- 开始新的编辑会话时重置状态，旧会话仍在结束的上传不会污染新会话。

[News 表单](../../apps/admin/src/views/content/news/modules/form.vue)、[Announcement 表单](../../apps/admin/src/views/content/announcement/modules/form.vue) 和 [About Us 页面](../../apps/admin/src/views/content/about-us/index.vue) 分别在原有打开或加载时机重置该状态，并在原有保存顺序中调用 `validateBeforeSubmit`。该名称明确说明检查会在不允许提交时显示提示，不把它伪装成纯布尔查询。页面不再分别维护上传计数、失败标记及两段保存门禁。没有调用者的 `useImageUpload` 转发函数已从底层上传文件移除；`uploadImage` 和 `validateImage` 仍是该 adapter 的直接能力。

### 明确保留在各 feature 的内容

| 编辑入口 | 保留的完整职责 |
| --- | --- |
| News | 标题／正文语言草稿及校验、封面文件与对象键、本地发布时间转 UTC、创建或更新、Drawer 关闭与未保存判断。 |
| Announcement | 标题／正文语言草稿及校验、详情加载、Scope、Recipients、已启用时的 Scope 限制、创建或更新、Drawer 关闭与未保存判断。 |
| About Us | 纯正文语言草稿及校验、单例加载与更新、编辑权限、保存后更新比较基准、路由离开确认。 |

这次没有建立通用 Content 表单或共同语言内容类型，也没有给 About Us 增加标题。现有请求类型、原文提交、可选语言过滤、News 发布时间转换、提示文案、权限、API 和框架生命周期保持。没有新增访问目标，Role 无变化；没有新增领域词汇或需要 ADR 的长期决定。

### 验证依据

新增的共同状态测试直接执行真实 `useBodyImageUpload`，以上传 adapter mock 提供成功、失败和挂起事实，验证进行中阻断、失败阻断、成功恢复以及新编辑会话隔离。三处现有 workflow 测试继续通过，证明各真实页面都接入该共同状态并保持保存行为；底层上传协议仍由既有 `use-image-upload.test.ts` 验证。

本批运行 Admin 全量测试：65 个测试文件、334 项测试通过。文件重命名后，聚焦的共同状态、三页 workflow 和底层上传共 5 个文件、30 项测试再次通过；Admin 类型检查、格式化、仓库 lint 和生产构建通过。测试过程中仍出现仓库既有的 Happy DOM teardown `AbortError` 日志，最终退出码为 0。

## Content 子记录 CRUD 包装 · 第 05 项实施记录

基线为第 04 项提交 `c8991450`。本批按确认的范围删除 `AboutUsVariantService`、`AboutUsVariantServiceImpl`、`AnnouncementRecipientService` 和 `AnnouncementRecipientServiceImpl`，没有扩展清理其他 Service／Impl。

### 实际职责调整

[AboutUsServiceImpl](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/service/impl/AboutUsServiceImpl.java) 现在直接依赖 [AboutUsVariantDao](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/dao/AboutUsVariantDao.java)。查询仍按 Locale 排序；更新仍按“校验正文 → 删除旧语言内容 → 批量插入新内容”执行，并继续由 `updateAboutUs` 的事务覆盖整个替换过程。

[AnnouncementServiceImpl](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/service/impl/AnnouncementServiceImpl.java) 现在直接依赖 [AnnouncementRecipientDao](../../apps/server/fission-core/src/main/java/com/gnilc/fission/content/dao/AnnouncementRecipientDao.java)。接收人数、适用公告、管理详情和列表汇总的查询条件保持；`replaceRecipients` 仍计算差量，只删除移出的 Customer、只插入新增 Customer，并保留未变化的成员记录。创建、更新、启用和删除的原事务边界及主记录锁保持。

两处批量保存使用 MyBatis-Plus 3.5.14 已有的 `BaseMapper.insert(Collection<T>)`，默认批次大小与旧 `saveBatch` 同为 1,000。没有增加逐条插入循环、通用 Repository 或新的项目包装。新批量入口没有旧 `SqlHelper` 的显式 Spring 异常翻译，因此不宣称内部异常类型相同；Content 没有按该异常类型分支，对外仍由统一异常处理返回 HTTP 500 和通用错误。

删除四个声明后，业务代码的依赖直接表明它在使用具体 DAO；About Us 的整体替换与 Announcement 的成员规则仍由各自完整业务 Service 拥有。持久化 BO、数据库结构、HTTP 契约、权限、唯一约束和物理删除遵循当前实现及 [ADR-0030](../adr/0030-model-content-owned-value-rows-without-independent-lifecycle-fields.md)。没有新增领域词汇或需要 ADR 的决定。

### 验证依据

[ContentApiIT](../../apps/server/fission-core/src/test/java/com/gnilc/fission/content/api/ContentApiIT.java) 继续沿真实 HTTP 和 MySQL 验证 About Us 首次配置、再次整体替换并移除旧语言，以及公告保存 1,000 个接收人和成员差量更新。新增的两项失败验证在隔离数据库临时安装插入失败触发器：

- About Us 已删除旧内容、批量插入失败后，接口返回既有 HTTP 500／通用错误，原英文正文仍存在；
- Announcement 已替换语言内容并删除旧接收人、批量插入新接收人失败后，原英文标题和原接收人均恢复。

触发器在每个场景的 `finally` 中删除。它们只提供真实数据库失败事实；事务回滚和对外响应由实际应用链产生。测试不把具体 MyBatis／Spring 内部异常类型作为契约。

验证结果：两个 Service 单元测试类共 8 项通过；Maven reactor 813 项快速测试通过；`ContentApiIT` 16 项通过，其中两项为上述回滚场景。`pnpm format` 和 `pnpm lint` 通过。实际命令：

```sh
env 'api.version=1.40' mvn -f apps/server/pom.xml --batch-mode --no-transfer-progress -pl fission-core -am verify -Dit.test=ContentApiIT -Dfailsafe.failIfNoSpecifiedTests=false
```

## Setting 分组编辑 · 第 06 项实施记录

基线为第 05 项提交 `0811cd8f`。用户确认完整实施 spec 后，本项已于 2026-09-09 实施并按要求本地提交、未推送。Payment、Withdrawal、Work、Referral Level 四个页面现在各自拥有完整编辑流程；公共能力限于页面样式、星期／时区选项和原未保存离开确认。Element Plus 表单接入、业务行为、HTTP 契约、路由与 access code 保持。

### 现有问题

[Payment](../../apps/admin/src/views/setting/payment/index.vue)、[Withdrawal](../../apps/admin/src/views/setting/withdrawal/index.vue)、[Work](../../apps/admin/src/views/setting/work/index.vue)、[Referral Level](../../apps/admin/src/views/setting/referral-level/index.vue) 四个入口在实施前都只渲染 `DomainSettingPage` 并传入 `kind`。完整编辑逻辑集中在一个现已删除的总组件中：

- `DomainSettingForm` 合并四组共 14 个字段，每个实例都初始化所有组的默认值；
- 标题、更新 access code、请求加载、输入校验、提交内容和模板分别根据 `kind` 分派；
- 未保存判断序列化整个总表单，而非只表达当前组的编辑字段；
- 支付域名的错误状态和 watcher、星期及时区选项，即使不是当前组所需也在同一个组件中初始化。

例如理解 Work 的编辑需要识别它只使用 `allowedWeekdays` 与 `timeZone`，并在总状态、加载、保存和模板的对应分支间对照。Withdrawal 的 8 个字段则分布在总类型、总默认值、时间窗口校验、金额转换、请求组装及保存后回填等位置。当前各组件实例的响应式状态独立；本项没有证据表明页面已经串用数据或请求错误，问题是同一组的完整职责被分散在跨组分派之中。

### 各组已有的实际区别

| 组 | 当前编辑内容与行为 |
| --- | --- |
| Payment | 编辑一行一个 redirect origin；加载把逗号串转成多行，保存检查 URL、重复 origin 并转回逗号串。现有规则允许 fragment，提交时取 `url.origin`。 |
| Withdrawal | 手续费率、最小／最大金额、提交窗口开关、星期、开始／结束时间、提交时区；开启窗口时要求星期与有效时间范围，金额使用已有工具规范化为正整数单位，并仅在保存成功后回填。 |
| Work | 工作星期与工作时区；工作星期可为空，含义是暂停 Complete Work；时区独立于提现提交时区。 |
| Referral Level | L1／L2／L3 奖励比例，以字符串提交；现有页面不增加独立的保存前业务校验。它与 Referral Tier 配置是不同职责。 |

这些区别由现有 [Setting API 类型与请求](../../apps/admin/src/api/system/setting.ts) 及各业务契约表达。相同的星期控件或时区选项不表示业务校验相同：Work 的空星期有合法含义，Withdrawal 开启提交窗口时空星期会被拒绝。

### 第一轮已确认的职责方向

已确认将每组完整编辑逻辑放回对应现有 `index.vue`：只持有自己的字段、自己的加载／转换／校验／提交，以及页面标题和更新 access code。撤掉 `DomainSettingPage`、`SettingKind` 和 `DomainSettingForm` 的跨组总分派。目标是从所属页面理解一组完整行为，无需再追踪其他组的分支。

现有公共样式 `setting-page-layout.css`、请求客户端和金额工具继续复用。星期标签和时区选项由 Work／Withdrawal 共用。当前独立的注册与 Customer Support 页面作为相邻实现参考，不扩大到本批修改。

路由组件路径、既有访问目标、Role 归属和 HTTP 数据契约保持；编辑实现拆分不等于拆分管理角色。Payment／Withdrawal 仍属于现有资金规则设置管理能力，Work、Referral Level 继续沿用各自已确立的角色归属。没有新增领域词汇，也没有当前需要新增 ADR 的决定。

### 第二轮已确认：公共能力与表单接入

已确认公共范围限于已有页面样式、Work／Withdrawal 的星期标签和时区选项，以及四页原有的未保存离开确认交互。各页计算自己是否有未保存修改；共同确认能力接收该事实，并按原提示和选项返回能否离开。加载、字段转换、校验、保存、成功后更新比较基准继续由每组负责，不增加按组类型分派的公共加载／保存框架。原 `confirmDrawerClose` 具有不同的按钮配置，不能未经处理直接替换当前 Setting 确认行为。

已确认本批保留既有 Element Plus `ElForm` 和控件接法。当前校验由页面在点击保存时执行，没有调用 `ElForm.validate`；将规则迁入 `useVbenForm` schema 默认会引入 blur／change 校验，以及需要额外核对的字段回调和提交入口。现有 Vben adapter 支持这些控件，技术上可以迁移，但完成此次组职责拆分并不需要同时更换表单接入。这里选择保留已有框架能力，不建立新的动态表单引擎。

数据类型按下方完整 spec 落到具体字段。Payment 多行编辑与逗号传输有实际差异；Work／Referral Level 复用已有请求代码类型。Withdrawal 的时间控件清空产生 `null`，在待校验输入类型中如实表达，保留原提交及服务端拒绝行为，不把 `null` 偷换成空字符串。

### 现有验证与迁移约束

`finance-settings.test.ts` 当前挂载真实总组件，覆盖 Payment 多行转换、非法 pathname 拒绝及 fragment 处理，Withdrawal 金额字符串规范化和小数拒绝，以及 Work 独立读取、保存失败后保留输入并重试。后半的 Referral Tier 测试属于另一项，不能当作 Referral Level 覆盖。现有测试尚未直接覆盖 Referral Level 加载保存、四组加载失败重试及 Withdrawal 窗口校验；本轮不宣称这些行为已验证。

迁移时需要保留当前差异：Payment 成功后仍保留原多行编辑文本；Withdrawal 仅在成功后回填金额规范值，窗口关闭也继续发送现有星期和时间字段；四组的离开确认使用原有选项。相邻注册／客服页具有不同的字段规范化和确认配置，不能作为复制整套流程的依据。

### 第 06 项完整实施 spec 与结果

#### 目标与文件范围

将 Payment、Withdrawal、Work、Referral Level 四组的完整编辑逻辑放回 `apps/admin/src/views/setting/` 下各自现有 `index.vue`。每页拥有本组字段和默认值、标题、更新 access code、加载、校验、转换、保存、比较基准及原控件模板。删除 `components/domain-setting-page.vue`、`SettingKind`、`DomainSettingForm` 及所有关联导入和 `kind` 分派，不保留兼容入口。

涉及四组页面、Setting 内公共选项和确认函数、确需调整的请求输入类型、对应页面测试及评审报告。注册、Customer Support、Referral Tier、Server Setting 实现和审计不属于本批。

#### 每组流程与保持的行为

| 组 | 具体迁移内容 |
| --- | --- |
| Payment | 仅持有多行 redirect origins 和本组错误状态；保留逗号／换行转换、逐行 trim、去空行、URL origin 校验和重复判断。HTTPS 与 loopback HTTP 规则、fragment 处理保持。非法输入仍显示本组行内错误，编辑后清除错误；成功后保留原编辑文本并更新基准。 |
| Withdrawal | 仅持有费率、金额上下限和提交窗口的 8 个字段。保存时仍先判断启用窗口的星期、时间完整性和先后关系，再使用现有精确字符串工具处理金额。成功后才回填规范金额。窗口关闭时仍发送原星期、时间和时区字段。费率等服务端校验继续由 Server 执行，不补入当前页面没有的规则。 |
| Work | 仅持有 `allowedWeekdays`、`timeZone`，只使用 Work 的读取和更新请求。保留空星期的合法含义，与 Withdrawal 的星期／时区独立。 |
| Referral Level | 仅持有 `level1Rate`、`level2Rate`、`level3Rate`，以字符串传输。保留原控件限制及请求行为，不添加新的保存前范围校验，不混入 Referral Tier 配置。 |

四页继续使用 Element Plus 表单和原控件。保留点击保存时的校验时机、提示方式和执行顺序；不迁移至 `useVbenForm` schema，不添加默认提交／重置或键盘提交行为。

每页保留自己的 `loading`、`loadFailed`、`saving`、已保存基准和 dirty 计算。dirty 只比较本组字段，继续按原编辑值比较；保留加载时重置本组默认值、成功时更新基准、失败时显示重试及 `finally` 清理。保存失败后保留输入与原基准，不显示成功；保存成功才更新基准。按钮的原禁用／loading 条件和首次加载期间的交互不顺带改动。

#### 公共能力

继续使用现有 `setting-page-layout.css`、请求客户端和 `canonicalizePositiveIntegerAmount`，不复制实现。

在 Setting 内提供星期／时区选项能力，供 Work 和 Withdrawal 使用。星期值仍来自唯一的 `SettingApi.Weekdays`；标签使用原本地化资源；时区仍由 `Intl.supportedValuesOf('timeZone')` 提供，保留原 fallback。共享选项不持有页面所选值，也不决定本组的业务校验。

在 Setting 内集中原未保存离开确认。函数接收页面计算的 `changed: boolean`；没有修改时直接允许离开，有修改时使用原文案和 `{ type: 'warning' }` 选项，确认返回 true、取消返回 false。每页仍自己注册路由离开钩子。此次不改造其他 feature 的确认工具。

#### 数据类型

| 组 | 编辑与请求类型 |
| --- | --- |
| Payment | 页面使用 `PaymentSettingFormValues`，`redirectOrigins` 明确表示多行编辑文本；请求继续使用 `SettingApi.PaymentSetting`，表示逗号分隔的传输内容。 |
| Work | 编辑和提交直接复用 `SettingApi.WorkSetting`，不增加同义 FormValues／Input。 |
| Referral Level | 编辑和提交直接复用 `SettingApi.ReferralLevelSetting`，不增加同义 FormValues／Input。 |
| Withdrawal | 读取结果继续使用 `SettingApi.WithdrawalSetting`，时间为非空字符串。请求代码定义 `WithdrawalSettingInput`，沿用其余字段，只将 `submissionStart`、`submissionEnd` 描述为 `string \| null`，如实承接当前控件清空后提交的待校验值；编辑直接复用该输入类型，不再复制一份 FormValues。 |

Withdrawal 的可空输入描述现有请求形状，不表示 `null` 是 Server 可接受的有效时间配置。窗口开启时继续由原页面检查阻止空时间；窗口关闭时按原逻辑提交当前值，Server 继续执行现有校验。该类型调整不改变 JSON 字段、请求内容、可保存配置或错误结果，也不使用断言隐藏类型差异。

#### 路由、权限与契约

四组路由及菜单组件路径保持为现有路径，更新按钮分别使用 `setting:payment:update`、`setting:withdrawal:update`、`setting:work:update`、`setting:referral-level:update`。保留所有 HTTP 方法、路径、字段和原值精度，不修改角色目录或后台业务规则。

#### 验收与交付

将现有四组 workflow 测试改为挂载各自真实页面；同文件中无关的 Referral Tier 测试保持其原职责。验证每组只读取／提交自己的数据，Payment 转换和提示、Withdrawal 精确金额与窗口规则、Work 失败保留输入和重试均保持；补齐拆出的 Referral Level 请求接线，以及受影响的加载失败、未保存确认和时间清空行为。合作者只提供请求结果，断言由真实页面执行产生。

运行 `pnpm test:admin`、Admin typecheck、`pnpm format`、`pnpm lint` 和 `pnpm build:admin`。检查旧类型／总组件／kind 引用清零、四个菜单组件路径仍可解析、最终差异无无关业务修改。

已更新本记录及 `docs/.tmp/architecture-refactoring-overview-20260907.html`，记录实际职责变化、验证结果和限制。本批按用户要求本地提交且未推送，提交标识以 Git 历史为准。

### 实际实施与验证

四个现有 `index.vue` 已分别接管本组的状态、加载、校验、转换、保存、dirty 基准、标题、access code 和模板。总组件已删除，应用源码中不再存在 `DomainSettingPage`、`SettingKind`、`DomainSettingForm` 或四组 `kind` 分派。四个菜单仍指向原组件路径，生产构建确认路径可解析；本项没有新增或改变 Admin access surface，因此 Role 目录、Permission、Menu 和 access code 均无变更。

本批当时的 `confirm-setting-page-leave.ts` 只封装原未保存离开确认，现已在第 14 项由 [公共确认入口](../../apps/admin/src/adapter/confirm-discard-changes.ts) 替代；[setting-schedule-options.ts](../../apps/admin/src/views/setting/setting-schedule-options.ts) 只生成 Work／Withdrawal 共用的星期标签与时区选项。加载、保存与业务校验没有进入公共 helper。Payment 使用页面本地多行编辑类型；Work 与 Referral Level 直接使用各自 API 类型；[Setting API](../../apps/admin/src/api/system/setting.ts) 增加 `WithdrawalSettingInput`，只如实表达时间控件可产生的 `null`，读取类型与 Server 规则未放宽。

[finance-settings.test.ts](../../apps/admin/src/views/setting/__tests__/finance-settings.test.ts) 已改为挂载四个真实页面。13 项聚焦测试验证 Payment 转换、错误与 dirty，Withdrawal 精确金额、窗口校验和清空时间，Work 独立请求与失败重试，Referral Level 接线，以及四页各自的加载失败重试。同文件的 Referral Tier 用例保持原职责。

验证结果：`pnpm test:admin` 的 65 个测试文件、337 项测试通过；聚焦文件 13 项通过；Admin typecheck、`pnpm format`、`pnpm lint` 和 `pnpm build:admin` 通过。构建生成四个原路由页面 chunk，未发现旧总组件或 `kind` 引用。

## Setting 值与审计流转 · 第 07 项实施记录

基线为第 06 项提交 `f52c11ba`。用户确认完整实施 spec 后，本项在 Server 的 Setting module 内将“确定变化”与“应用变化”分成两个阶段。各组继续拥有自己的输入、组合规则、规范化、缺行语义和锁定顺序；共同能力使用同一项变化事实完成值写入与审计追加。

### 原问题与设计成果

Withdrawal 和 Work 原先分别维护 `keys`、`values` 两份列表，通过相同下标关联 Setting Key 与规范新值；Withdrawal 的金额和窗口校验又通过 `values.get(n)` 解释位置含义。共同 `updateSettings` 随后维护 `changed` 与 `oldValues` 两份列表，再依靠下标组装审计。Referral Level 复制了一套锁定、判定、Admin 解析、写值和写日志循环，Payment 与 Customer Support 则分别直接构造 `SettingLogBo`。

本批新增两个 package-private 不可变内部类型：[SettingValueUpdate](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/service/SettingValueUpdate.java) 将已校验的 typed Key 与规范新值绑定；[SettingValueChange](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/service/SettingValueChange.java) 将同一 typed Key、当前持久化记录、审计旧值和新值绑定。共同应用能力只从该 Key 取得持久化与日志名称，并检查已有记录名称相符，避免更新记录与审计名称再次分离。两个类型表达的是更新意图和已确认变化两种不同状态，没有套用 Bo、Dto、Vo、Row、Model 或 Data 后缀。

[SettingChangeApplication](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/service/SettingChangeApplication.java) 是具体应用这些变化的共同能力，不配 Java 接口或 Impl。空变化列表直接返回；确有变化时只解析一次当前真实 Admin ID，并按列表顺序依据 `current` 与 `newValue` 创建、更新或删除 Setting。每次持久化后立即从同一个 `SettingValueChange` 构造 Setting Log，DAO 影响行数仍必须为一。它参与各组公共方法已有的事务，没有建立独立事务或新的传播行为。

[SettingService](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/service/SettingService.java) 的 `lockRequiredChanges` 按输入顺序锁定必存 Setting、检查规范旧值并只形成实际变化。Withdrawal 的八项规范值和组合校验改为具名局部变量，不再使用数字下标；Work 与 Referral Level 使用显式 `SettingValueUpdate`，Referral Level 的重复循环已删除。原 `updateSettings`、`appendSettingLog` 和 `replaceSetting` 已删除，Payment 也不再直接构造日志。

### 各组差异保持

| Setting 组 | 保持的语义 |
| --- | --- |
| Withdrawal / Work / Referral Level | 所有规定 Key 必须存在，旧值必须为对应 typed key 的规范格式；只写实际变化项。 |
| Reg Gift | 记录必须存在，金额按原规则规范化；仍先锁礼金，再锁正常注册国家列表。 |
| Reg 国家列表 | 缺行继续等价于 `[]`；提交空集合不创建记录，首次非空创建时日志旧值仍为 `[]`。 |
| Payment | 缺行继续允许创建，日志旧值为 `null`；既有 origin 解析和规范化比较保持。 |
| Customer Support 链接 | 缺行可创建，`null` 继续表示删除；有效字符串原样持久化，不增加 trim。 |
| SUPPORT_HOURS | 必须存在，原非空白和 4,000 codepoint 校验保持；原始空白继续保留。 |

所有六个公共更新方法继续使用原 `@Transactional`。各组先完成全部校验和既有顺序的行锁，再交给共同能力写入。Customer Support 仍先锁 `SUPPORT_HOURS`，再锁 support、channel、bot，实际变化仍按 support、channel、bot、hours 顺序应用。无变化时不查询 Admin、不写 Setting、不写日志。HTTP、DTO、VO、JSON、权限、Role、表结构和日志分页查询路径均未改变。

### 验证依据与当前状态

[SettingServiceTest](../../apps/server/fission-core/src/test/java/com/gnilc/fission/setting/service/SettingServiceTest.java) 继续运行真实 `SettingService`，并接入真实 `SettingChangeApplication`；DAO、身份和消息仍只提供外部事实。Withdrawal 多字段场景现在逐项断言持久化值与日志的 `name / oldValue / newValue / adminId` 对应，能够发现位置错配。聚焦 27 项以及 `pnpm test` 全部通过：workspace 128 个文件／878 项、Mobile 44 个文件／160 项，Server 快速测试中 `fission-core` 为 636 项。`pnpm format` 与 `pnpm lint` 通过；workspace 测试仍输出仓库既有的 Happy DOM teardown `AbortError`，最终退出码为 0。

[SettingApiIT](../../apps/server/fission-core/src/test/java/com/gnilc/fission/setting/api/SettingApiIT.java) 新增日志插入失败场景：先显式删除可选国家列表记录，再由 MySQL 临时触发器在 Setting 已准备更新后拒绝 `nv_setting_log` 写入；真实 HTTP 返回 500／业务码 10000，礼金修改、国家列表创建和日志均没有留下变化。该场景与现有并发 Reg 更新共同验证事务和锁链；触发器在 `finally` 中删除。该测试类 7 项全部通过。

完整 `pnpm verify:server` 通过：RBAC 集成测试 72 项、`fission-core` 集成测试 306 项及应用上下文验证均成功；既有 `E2eServerIT` 1 项按配置跳过。Docker 29 使用仓库既有的 `api.version=1.40` 兼容入口运行。实际命令：

```sh
env 'api.version=1.40' pnpm verify:server
```

本项不是已知业务错误修复，因此没有把新增测试描述为旧状态失败／新状态通过的 bug-fix 证据。

本批没有修改 Setting Log 的 Bo→Vo 分页读取路径，没有建立通用 Key/Value CRUD、组级 Processor／Strategy 或缺行行为开关，也没有拆分各 Setting 组的公共业务入口。实现已按用户要求本地提交且未推送，提交标识以 Git 历史为准。

## Referral Tier 数值类型贯通 · 第 08 项实施记录

基线为第 07 项提交 `78212283`。本项放弃旧报告中“区分展示、managed 输入与 FormValues”的方案，按后续确认把同一 Referral Tier Rule 的字段类型从数据库贯通到 Server、JSON、Admin 和 Mobile。REGULAR 与三档 managed rule 继续使用同一条规则类型；响应四档、更新三档由现有操作上下文和 Server 固定顺序校验表达，不新增排除 REGULAR 的类型。

### 类型与数据链

`threshold` 表达 Qualified Direct Referral 人数门槛，业务范围不需要 bigint。`nv_referral_tier.threshold` 已从 `bigint` 改为 `int`，初始化脚本同时修改既有表的字段定义；[ReferralTierBo](../../apps/server/fission-core/src/main/java/com/gnilc/fission/referral/entity/bo/ReferralTierBo.java)、[ReferralTierItemDto](../../apps/server/fission-core/src/main/java/com/gnilc/fission/referral/entity/dto/ReferralTierItemDto.java) 和 [ReferralTierVo](../../apps/server/fission-core/src/main/java/com/gnilc/fission/referral/entity/vo/ReferralTierVo.java) 均使用 `Integer`。JSON 与前端对应使用 number。

`rate` 在上述 Server 模型中统一使用 `BigDecimal`。Vo 通过 `@FormatBigDecimal(writeAsString = false)` 输出至少两位小数的 JSON number；请求 DTO 直接接收 JSON number。Service 不再使用正则校验字符串、`new BigDecimal(String)` 或 `toPlainString()` 复制，改为验证数值最多两位有效小数、严格递增且小于 100，并以 `RoundingMode.UNNECESSARY` 规范为两位后持久化。`13`、`13.5`、`13.50` 均为合法输入，其中 `13.5` 与 `13.50` 表达相同数值，`13.001` 仍被拒绝；对应消息从固定 `0.00` 字符串格式改为最多两位小数。

[SettingApi.ReferralTierRule](../../apps/admin/src/api/system/setting.ts) 的 `threshold`、`rate` 均为 number，并直接承担响应、页面编辑和更新输入。`ReferralTierRuleUpdate` 与 `ReferralTierRow` 已删除；加载不再执行 `Number`，保存不再用 `toFixed` 重组请求，只过滤出原有三档 managed rules 后直接提交。两位小数只在 REGULAR 的最终展示位置格式化。

[ReferralApi.TierRule](../../apps/mobile/src/api/core/referral.ts) 同样使用两个 number；Referral Tier 详情直接使用 threshold 计算进度，只在展示 rate 时保留两位。该持久化规则还进入 Team Overview，因此 [TeamOverviewVo](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/TeamOverviewVo.java) 的 `currentTierRate` 同步改为数值 JSON 的 `BigDecimal`，`nextTierThreshold` 同步改为 `Integer`，Mobile 接口和页面使用 number。`qualifiedDirectReferralCount`、`nextTierRemaining` 等仍是 Long 计数和 JSON string，它们不是本次修改的同一字段；精确金额的 decimal string 契约也保持。

### 保持的行为和验证

HTTP 路径、响应的 REGULAR／GOLD／PLATINUM／DIAMOND 顺序、只更新 GOLD／PLATINUM／DIAMOND、门槛及 rate 严格递增、rate 上限、事务、权限、dirty、加载失败和保存状态保持。JavaScript number 不保留 `13.00` 的尾随零，Admin 与 Mobile 只在用户可见的百分比位置格式化为两位；类型转换不再混入传输流程。

聚焦验证结果：四个 Server 单元测试类 25 项通过；Admin 全量 65 个文件／337 项通过；Mobile 两个直接相关文件 10 项通过；Admin 与 Mobile typecheck 通过。真实 MySQL 的 `ReferralTierMapperIT` 与 `CustomerFinanceSchemaIT` 共 14 项通过，后者明确断言 `threshold` 为不可空 `int`。

仓库 `pnpm test` 通过：workspace 128 个文件／878 项、Mobile 44 个文件／160 项，Server 快速测试中 fission-core 636 项。`pnpm format`、`pnpm lint` 和 `git diff --check` 通过。完整 `env 'api.version=1.40' pnpm verify:server` 通过：RBAC 集成 72 项、fission-core 集成 306 项及应用上下文成功，既有 `E2eServerIT` 1 项按配置跳过。

本项同步修订 [标准第 1、15 条](standards.md)，把 Server 同一字段的 Java 类型一致、JSON 实际类型与前端声明一致写为正式要求；Long／bigint 和精确金额的既有例外仍保留。没有新增领域词汇、权限目标、兼容读取器或并行旧类型。

## Customer Session 登录失败恢复 · 第 09 项实施记录

本项只调整 Mobile Store 的本地失败恢复。`auth.login` 与 API `login` 虽然都表达登录，但职责不同：前者拥有取得 token、加载 Customer 信息和维护本地 Session 状态的完整流程，后者只拥有 `/customer/login` 的 HTTP 调用和区号协议转换。因此继续保留 Store 的 `LoginParams` 对象、API 的三个位置参数以及两者之间的对象拆解，不新增 `CustomerLoginInput`。`UserInfo = Customer` 也按已确认方案保留，现有 `userInfo`、`getUserInfo`、`getCustomerUserInfo` 和 `useAuthStore` 名称均未改变。

原 Store 在写入新 token 后用内层 `catch` 恢复 `accessToken`、`refreshToken` 和 `userInfo`，随后抛出的同一错误又进入外层 `catch`，重复恢复相同状态。内层分支已删除，登录请求失败和后续 Customer 信息加载失败现在统一由外层 `catch` 恢复调用前的三个本地状态并重新抛出原错误；`finally` 继续保证 `loginLoading` 复位。恢复没有改成 `$reset()`，因此调用前已有的 Session 仍能保留。

这不是 Server Session 的事务回滚。Server 已在 `/customer/login` 返回前创建 Session，`/customer/user-info` 是随后发起的独立请求；Mobile 的失败恢复只还原本地状态，不新增注销或补偿请求。注册页仍分别处理注册失败和注册成功后自动登录失败，两种不同结果没有合并。

[auth-store.test.ts](../../apps/mobile/src/test/auth-store.test.ts) 新增“原有 Session → 新登录取得 token → Customer 信息加载失败 → 恢复原 Session”的 Store 证据，同时保留从空 Session 失败后恢复为空、成功登录、退出及持久化测试。聚焦测试 1 个文件／6 项通过；Mobile 全量 44 个文件／161 项、typecheck、`pnpm format`、`pnpm lint` 和 `git diff --check` 均通过。恢复代码只有一个分支由源码检查确认，测试用于保护状态结果，不以测试数量证明结构。

## Withdrawal Account 跨页绑定 · 第 10 项实施记录

本项按已确认 spec 实施。用户已手动复现：选择第二页银行后，再进入选择页加载第一页或搜索其他银行，未改选返回时显示“请选择银行”，提交却仍携带原银行 ID。原因是旧草稿只保存 ID，绑定页从会被搜索替换的共享 `bankOptions` 反查名称，导致显示与提交使用不同的事实来源。

`binding.ts` 现在拥有 `WithdrawalAccountFormValues`、`binding.start()` 和 `binding.submit(paymentPassword)`。编辑字段保留持有人、账号和一份 `FinanceApi.PaymentBank`；名称显示与请求 ID 分别从同一对象的 `name` 和 `id` 取得，不再独立保存草稿银行 ID。请求仍使用现有 `WithdrawalAccountInput` 契约，持有人空白整理、账号去空白及 ASCII 大写处理保持不变。支付密码仅作为本次提交参数，不进入跨页状态。

绑定流程负责请求准备、调用 API 和仅成功后的草稿清理；失败直接交回绑定页，保留原始编辑值。绑定页继续负责密码验证交互、防重复提交、成功提示、返回历史、无响应后的导航及其他失败后的 Customer 信息刷新。`returnToAccountList` 已改为 `returnToAccount`。开始新绑定和成功清理同时重置已选银行；搜索、普通返回、密码弹窗取消和安全设置跳转不新增草稿清理行为。

搜索数组回到 `options.vue`，与既有分页、防抖、取消请求和过期响应处理一起使用。页面确认选择时写入完整银行对象。`model.ts` 仅保留已绑定账户查询状态及原有跨次访问、刷新行为；没有把它并入绑定草稿，也没有顺带改变账户读取策略。旧草稿、共享搜索数组、数组转发函数及 `BankOption`／`SavedBankAccount` 别名已移除。

| 当前问题 | 调整前 | 调整后 |
| --- | --- | --- |
| 选择与搜索混用 | 草稿 ID → 当前搜索列表 → 银行名称；重载第一页使名称丢失 | 用户选择 → 草稿保存银行对象；搜索只改变候选列表，显示与提交读取同一对象 |
| 状态归属混杂 | model 同时共享已保存账户、编辑草稿、搜索结果 | 已保存账户维持现有查询生命周期；绑定流程拥有跨页草稿；选择页拥有搜索结果 |
| 提交规则分散 | 绑定页准备输入 → API → 调用共享清空函数 | 绑定页调用 submit → 绑定流程准备输入及请求 → 成功清理／失败保留 → 页面反馈和导航 |

测试证据：新增真实 `RouterView` 挂载的三种跨页用例，通过页面输入、选银行、路由返回及提交验证显示名称与请求 ID 一致；HTTP mock 只提供银行列表及请求结果。修改前聚焦命令 `pnpm --filter=@app/mobile exec vitest run src/test/bank-account-view.test.ts -t 'keeps the displayed and submitted bank consistent'` 得到两项行为断言失败、一项通过：直接返回与搜索后返回显示“请选择银行”，明确改选正常。修改后相同场景通过，并验证实际输入整理和成功清空。新增无响应请求用例验证真实绑定流程保留原始草稿、页面清理临时密码及提交状态，保持既有返回路径。

原有测试主要 `mount(component)`，并未实际切换页面；不能据此声称原有完整跨页流程已被验证。现有身份刷新 mock 仍仅证明页面消费刷新结果。搜索数组改为页面局部状态后，卸载测试保留真实请求取消断言，不再检查已删除的共享数组；仍由既有在挂载页面内的测试验证过期响应隔离。

验证结果：Mobile 全量 44 个文件／165 项通过（其中账户页面文件 18 项），Mobile typecheck、仓库 format 和 lint、Mobile 生产构建均通过。报告中本项的源码链接检查通过，旧引用检索无残留。第 10 项已本地提交 `0aa61793`，未推送。本项没有新增领域词汇或需要 ADR 记录的架构决定。

## Announcement 确认与队列推进 · 第 11 项实施记录

用户确认采用公告队列统一加载、确认及推进的方案，并授权实施。重构依据为标准第 8–10、18–20 条及 ADR-0031；业务规则、Server 顺序、每次明确加载的固定队列和运行期间确认记录保持。

当前问题是职责和协议冗余，没有已复现的功能缺陷。旧 `shownAnnouncementIds` 只在关闭或确认后记录 ID，名称却表示“已经展示”。Home 同时负责记录确认、移除队首和重新设置 `announcementOpen`；弹窗先发 `update:modelValue(false)`，再发 `acknowledge`，有下一条时首页又将开关设为 true。这两个同步事件本身不构成闪烁、漏公告或重复确认的证据。

现在 `views/home/announcement.ts` 的 `useAnnouncementQueue()` 为每个 Home 实例创建队列，提供 `load`、`current`、`failed` 和 `acknowledge`。加载仍先清空当前队列及失败标记，再获取列表并过滤已确认 ID；失败只设置公告失败状态，保留独立重试及首页并行刷新。确认方法统一记录当前 ID 并移除队首，当前项从队列派生。

`stores/announcement.ts` 替代原 `stores/home.ts`，`useAnnouncementStore` 只保存当前应用运行期间的 `acknowledgedAnnouncementIds`，通过 `hasAcknowledged` 和 `acknowledge` 协作。队列不放进全局 Store，确认记录不放进 Home 局部变量；没有新增持久化、身份作用域或确认 HTTP 请求。

NoticeDialog 的唯一生产调用方是 Home。其 `modelValue`／`update:modelValue` 协议与中间关闭函数已删除，两个真实按钮直接发出相同的 `acknowledge`。Home 通过当前公告是否存在决定挂载，组件挂载时显示 Popup；队列耗尽后由 Home 移除组件。遮罩仍禁止关闭，正文、样式和按钮文案保持，未添加新的关闭途径。

| 关注点 | 调整前 | 调整后 |
| --- | --- | --- |
| 确认链路 | 弹窗关闭开关 → 首页记录 ID → 移除队首 → 重算开关 | 弹窗一次确认事件 → 队列记录并推进 → 当前项决定展示 |
| 加载职责 | Home 清空数组与开关、调用 API、过滤已确认项 | 队列 load 完成既有加载步骤，Home 负责调用与展示 |
| 生命周期 | Home 队列 + Home Store 的 shown ID | 每实例队列 + Announcement Store 的运行期已确认 ID |

验证通过真实 Home、队列、Pinia Store 和 NoticeDialog 完成：既有首页测试的确认路径已从手动 `$emit` 改为真实关闭／确认按钮点击，验证两条公告按序推进、确认记录及一次加载；运行期测试补充未确认离开再访问仍展示的场景，并继续验证确认后重访不显示、新应用运行期可再次显示。弹窗测试保留富文本、遮罩策略及两种按钮的事件验证。HTTP mock 仅提供列表或读取失败，未替代确认或推进规则；未为新增方法逐一增加重复测试。本项不是 bug 修复，不声称已有失败复现。

验证结果：聚焦 Home 与 NoticeDialog 两文件 10 项通过；最终 Mobile 全量 44 文件／165 项、Mobile typecheck、仓库 format／lint 和 Mobile 生产构建均通过。原 shown 命名、Home Store 路径及独立公告开关的代码引用已清理。第 11 项已实施并通过验证，用户已要求本地提交、不推送；提交记录以 Git 历史为准。现有词汇与 ADR-0031 已覆盖本项，没有新增 CONTEXT 词条或 ADR。

## Finance Records 业务页面独立、分页机制共享 · 第 12 项实施记录

用户确认完整 spec 后授权实施。最终方向为三个业务分别拥有自己的页面和数据，通用分页机制由应用级 hook 负责；撤销旧报告中整体移动共享组件的建议，也不实施 detailText getter 方案。完整契约见 [分页与页面设计](pagination-design.md)。依据为标准第 1、8–11、18–20 条，金额和账本语义继续遵循 ADR-0032、0036。

旧 `fund/ledger/records.vue` 通过 kind 同时承接充值、提现和账本，混合标签类型、详情状态和可选展示字段；模板还用 `detailKey === 'ledger.balanceAfter'` 判断是否格式化金额。这是职责与隐含协议问题，未声称有已复现的线上功能事故。新的充值和提现记录页直接使用 Deposit、Withdrawal，分别管理状态筛选、详情和专有操作；LedgerRecords 直接使用 LedgerEntry，仍在资金首页和余额明细页复用。统一 DisplayRecord、三个投影函数、kind、detailKind 和混合详情标题映射均已删除。

`composables/pagination.ts` 的 usePagination 接收 pageSize 与读取一页的函数，直接保留 API 业务类型，统一追加、刷新、失败状态及生命周期。仅有效成功请求更新列表与下一页；刷新失败保留原记录和续页位置。reset/cancel 及 scope 销毁会中止支持取消的请求并使旧请求失效；旧请求的结果和 finally 均不能污染新状态。公开 loading/refreshing 可对接 Vant，独立 pending 判定防止预设 UI 加载标记阻止真实请求。派生 error 供三个 Finance 列表沿用单一失败重试入口，不另外存储错误副本。PageResult 已归位 api/pagination.ts，各 API 消费者同步引用。

充值和提现分别在 setup 中为固定标签创建分页实例，保留原有按标签缓存和首次访问加载。各自的状态、详情、金额展示与继续支付均留在所属页面。充值／提现的样式与四语言文案分别归位，账本保留真实 Ledger 命名和嵌入样式。没有增加分页注册框架、统一展示模型或通用业务详情组件，也没有修改 Server、Admin、数据库和 HTTP 协议。

测试证据分工：真实 Finance 页面验证充值与提现状态筛选、金额、标签往返不重复请求、详情及详情失败重试；真实路由查询参数打开充值详情后，通过实际按钮验证继续支付使用原交易号与返回 Checkout URL。真实账本页沿用分页追加、完成与刷新替换测试，资金首页测试仍只证明 embedded 接线。新增 hook 聚焦测试使用延迟的外部请求结果，验证同页重试、刷新失败后继续下一页、末页仍可刷新、Vant 预设加载标记、重置后的旧成功／失败／finally 隔离、取消和 scope 销毁；没有 mock hook 自己的决策。此批不是声称修复已复现事故的 bug 批次，不用全绿数量替代修复复现证据。

验证结果：Mobile 全量 45 文件／174 项通过；模板格式收尾后的 Finance、Ledger、Fund、locale-setup 与 hook 聚焦 5 文件／18 项再次通过。Mobile typecheck、仓库 format／lint 和最终 Mobile 生产构建均通过。四语言迁移文案与 Git 基线值逐项核对一致；本项报告 9 个源码／设计链接有效，旧运行时代码引用无残留。只读复核发现取消测试原先没有直接证明续页位置，已补充取消后仍请求第 2 页的断言，并补充 reset 清空已有查询数据的验证。本项已获用户授权本地提交，不推送；提交记录以 Git 历史为准。News、银行搜索、Team 和 Market 未迁移；这些页面的已有差异用于约束 hook 契约，不能据此宣称全项目分页重构完成。没有新增 CONTEXT 词条或 ADR。

## 图片对象键命名与 Admin 头像展示 · 第 13 项实施记录

完整范围见 [实施 spec](image-reference-design.md)，实施前事实见 [扫描记录](image-key-scan.md)。用户确认 Product、Customer／Team 与 Admin 一起交付：Product 使用 `imageObjectKey`，头像使用 `avatarObjectKey`；数据库 `nv_product.image`、`sys_admin.avatar`、`nv_customer.avatar` 保持。BO 通过 `@TableField` 显式映射，头像继续保留 `FieldStrategy.ALWAYS`。DDL 仅纠正 Admin 初始化字段注释，没有结构迁移、数据更新或对象搬迁。

Server DTO／VO、Service 读写映射、比较与校验参数，以及 URL 派生注解同步。Product 加锁查询显式配置结果映射，Customer 祖先查询通过 XML resultMap 映射旧列，Team 查询将旧列投影为 `avatar_object_key`。Admin 输入的自定义 setter 与 `avatarObjectKeySpecified` 保留缺省不改／明确清空语义。没有合并持久化与 HTTP 类型，也没有改变原业务校验。

Admin 与 Mobile 请求／响应、表单编辑和回填同步新字段；Product 的独立编辑类型改为 `ProductFormValues`。图片组件、设置入口、CSS、框架展示 `avatar` 及上传 API 的 `objectKey` 保留原职责。Product 测试中的 `ProductForm` 是 Vue 组件导入名，不是被替代的编辑类型。Banner、News、富文本与金额／费率契约不在本项修改范围内。

Admin auth Store 在现有接入边界将业务 `avatarUrl` 提供给框架 `avatar`，同时继续向调用者返回业务信息。个人资料首次加载、保存后回填与再次提交均使用 `avatarObjectKey`，避免展示 URL 回流为输入。修复前的真实接口形状为 `avatar = key`、`avatarUrl = URL`；原 auth 测试却提供 `avatar = URL`，掩盖了错误。使用真实接口事实后，`pnpm exec vitest run --dom apps/admin/src/store/auth.test.ts` 在修复前 1 失败／3 通过，失败是框架得到 key 而非 URL；候选在相同命令及后续全量测试通过。最终 fixture 使用新 JSON 字段 `avatarObjectKey`，仍由真实 auth 完成展示适配。

验证证据按职责区分：真实 MySQL／HTTP 验证旧列读写、Product 加锁更新、Customer 祖先读取、Team 投影和图片 URL 派生；Admin 已有 Controller 与 Service 集成证据分别验证 JSON 缺省标记和持久化清空。新增个人资料工作流测试执行真实页面与 auth，框架表单 stub 只提供表单入口，外部 API 提供对象键与 URL，验证保存后再次提交仍使用对象键。Mobile 真实设置页通过外部上传结果验证原键保留、新键提交与 null 清空。auth 测试证明框架 Store 接收到正确展示值，本轮未进行浏览器截图或线上图片加载复现。

权限复核：本项只改现有 Product、Admin 管理／自服务、Customer 资料／查询与 Team 的字段名称，所有 HTTP 路径、方法、Permission、Page Menu、Button Menu 和角色归属保持；无新增访问目标或授权范围变化。沿用已有 Image Object Key 词汇，没有新增 CONTEXT 词条或 ADR。

标准复评：第 1、13 条的真实 BO 与 HTTP 契约区分保持；第 15 条的新 JSON 字段与两端声明一致；第 16 条的 ProductFormValues 只表达实际编辑差异；第 18 条保留框架及展示上下文中的简洁名称；第 19 条覆盖 SQL、注解、缓存、表单和测试引用链，第 20 条按具体行为及映射证据验收。命名明确和展示修复是本批成果，不以文件数量或测试数量声称 module 深度增加。

实施时进一步确认 AdminCacheService 将 AdminVo JSON 保存 30 分钟，旧键会跨进程保留旧 `avatar` 结构。因此只将用户信息键切换为 `sys:admin:user-info:v2:`；旧键按原 TTL 过期，读取、失效及延迟删除仍共用现有 key 方法，角色和菜单缓存保持。前端用户资料不持久化，不需要对应版本迁移。此项是实际序列化字段改名的关联收尾，没有增加恢复框架或旧 JSON 双读。

缓存隔离测试以 Redis 协作者提供旧键下的旧 JSON，真实 AdminCacheService 决定读取哪个键。保持旧前缀时，现有测试 ObjectMapper 拒绝旧 `avatar` 字段，聚焦命令失败；切换前缀后，相同命令通过并证明使用 loader 的当前信息。该证据证明版本键选择，不将测试 ObjectMapper 的严格策略冒充所有运行环境的配置；运行时忽略未知字段也会丢失原对象键。真实 Redis 集成另验证新字段往返、命中和更新失效，二者证据不同。

缓存红绿命令：`mvn -f apps/server/pom.xml --batch-mode --no-transfer-progress -pl fission-core -am '-Dtest=AdminCacheServiceTest#userInfoWithRenamedFieldsDoesNotReadThePreviousCacheContract' -Dsurefire.failIfNoSpecifiedTests=false test`。初次 Server 验证遇到 Docker 29 与旧客户端默认 API 版本不兼容，通过进程变量 `JAVA_TOOL_OPTIONS='-Dapi.version=1.44'` 运行真实容器；未修改仓库或宿主持久配置。

最终验证：Admin 全量 66 文件／338 项、Mobile 全量 45 文件／175 项通过；两端 typecheck、仓库 format／lint 与两端生产构建通过。完整 `JAVA_TOOL_OPTIONS='-Dapi.version=1.44' pnpm run verify:server` 通过，包含 fission-core 快速测试 636 项、集成测试 306 项及最终应用启动检查，既有 E2eServerIT 1 项按配置跳过。随后缓存版本收尾的 `AdminCacheServiceTest` 6 项及真实 Redis／MySQL 的 `AdminCacheServiceCacheIT`、`AdminQueryCacheIT` 共 6 项再次通过；未据此声称重新执行了完整 Server suite。专项命令为同一进程变量下 `mvn -f apps/server/pom.xml --batch-mode --no-transfer-progress -pl fission-core -am -Dtest=AdminCacheServiceTest -Dsurefire.failIfNoSpecifiedTests=false -Dit.test=AdminCacheServiceCacheIT,AdminQueryCacheIT -Dfailsafe.failIfNoSpecifiedTests=false verify`。旧字段运行时引用、注解字符串及所有自定义查询已复核，保留的旧名称仅属于数据库或展示等原契约；文档链接、格式和 diff 检查通过。用户已要求本项本地提交，不推送，提交记录以 Git 历史为准。

## 未保存修改确认 · 第 14 项实施记录

按 [完整 spec](discard-changes-design.md) 实施。公共能力迁至 `apps/admin/src/adapter/confirm-discard-changes.ts`，由 `confirmDiscardChanges(hasUnsavedChanges, options?)` 统一拥有询问、默认文案与布尔结果；`options` 及两个按钮文本字段分别可选，缺省字段各自按调用时的当前语言取值。没有新增通用 MessageBox 配置器、hook、状态 Store、Drawer wrapper 或路由注册器。

26 个 Drawer 调用者和 8 个路由页面已接入同一入口。删除 System 内的 dirty.ts、Setting 的 confirm-setting-page-leave.ts 和四处内联确认；迁移原 helper 测试与调用者 mock。About Us、注册设置、客服设置保持原动作按钮；Payment、Withdrawal、Work、Referral Level 设置和 Finance Referral Tier 按用户确认统一为“放弃修改／继续编辑”。现有入口均使用默认配置，没有人为新增按钮差异。

四个共同文案归入 `page.unsavedChanges`，中英文值保持。页面继续拥有原 dirty 判定、saved 放行、初始快照和保存后重置：News 仍共同比较普通字段和语言 variants，Checklist 仍比较去重排序后的选择。确认入口只返回能否离开，框架 Drawer 和路由继续拥有关闭／导航过程。其他业务确认、HTTP、权限、菜单、角色、数据及 Mobile／Server 保持，无新增 Admin 访问目标。

测试证据：真实 helper 的 10 项测试覆盖无修改不询问、确认允许、取消／关闭阻止、调用时语言、options 省略／空对象以及两个按钮的单项／双项覆盖。MessageBox mock 只提供外部用户选择，翻译 mock 只提供当前文案，默认合并与结果处理由真实 helper 执行。About Us、注册及其他 Setting 的既有真实页面测试验证修改、取消和保存后离开；Drawer workflow 的 helper mock 仅证明页面修改判定接线。没有重复建立框架生命周期测试，本项也不声称修复了已复现故障。

Admin 全量 66 文件／345 项、typecheck、仓库 format／lint 与生产构建均通过。旧名称和旧文案的运行时引用已清理，文档历史事实注明所属批次，失效源码链接已归位。用户已于 2026-09-11 要求本地提交，不推送，提交记录以 Git 历史为准。

## 16. 前后端字段类型对齐 · 独立重构待办

状态：方向已确认，待全范围排查与逐 feature 制定实施 spec。范围为 `apps/admin`、`apps/mobile`、`apps/server`。正式依据是 [标准第 1 条](standards.md#1-数据类型总原则) 和 [第 15 条](standards.md#15-前后端业务接口数据的命名)，本项记录待办范围与交付成果，不另立一套标准。

第 08 项已完成 Referral Tier 的具体改造，但不能据此认定整个项目已完成字段类型对齐。其他 feature 可能存在类似问题：后端字段经过 Bo、Dto、Vo 时改变类型，JSON 实际类型与前端声明不符，或响应、页面编辑、提交之间反复转换，并为这些转换维护同义类型。其他问题的具体位置尚待排查，不将所有转换一律判为缺陷。

排查与重构沿两条实际数据链展开：

```text
响应：数据库／查询结果 → Server Bo／Vo → 序列化 → JSON → 前端类型与使用位置
提交：前端编辑值 → 提交数据 → JSON → Server Dto → 业务处理与持久化
```

| 待排查点 | 已确认的处理方向 |
| --- | --- |
| 同一业务字段在 Server 各模型中的类型不同 | 业务含义、范围和精度相同时尽可能使用相同 Java 类型，传输表示由序列化边界负责。Bo／Vo 是否独立仍按已有职责标准判断。 |
| JSON 实际类型与前端声明、提交内容不一致 | 对齐真实运行时契约与 TypeScript 类型；类型声明本身不会执行转换。 |
| 仅为字符串与数字往返转换维护 Row／Update／FormValues 等类型 | 先消除没有业务依据的类型差异，再删除同义类型和调用处转换；确有编辑语义差异的类型继续保留。 |
| 数据库或 Java 整数类型超出当前业务需要 | 根据已确认的业务范围判断是否收窄；不能为了让 JSON 变成 number 批量把 Long 改成 Integer。 |

Long／bigint／BigInt 的传输按既定例外处理：JavaScript number 不能精确覆盖其完整取值范围，前端以 string 保存、展示和提交；普通 ID 等无需运算的字段无需转 number。确需运算的字段单独核对其范围和计算语义。精确金额的 decimal string、时间协议，以及只为用户展示两位小数等格式化继续按现有契约处理；本项追求消除无必要的转换，不以转换数量清零为验收目标。

交付时按 feature 形成字段清单，逐项记录 Server 类型、实际请求／响应 JSON 类型、前端声明与编辑值类型、差异原因和处理结论；将已对齐字段、必要差异与待修改项标明。每个实施批次同步受影响的数据库、Server、前端消费者和契约验证；完成范围以清单和实际引用链为证，不以第 08 项的测试通过替代其他 feature 的排查。

第 08 项作为已完成案例引用，本轮仅登记本项待办，没有开始其他 feature 的类型迁移，也没有改变它们的 JSON 或数据库契约。

## 支付交易号 · 第 15 项实施记录

按已确认方案，将 `utils.IdUtils` 归位为 `payment.PaymentTransactionNumbers`，公开方法为 `generate()`、`isValidFormat(String)`。5 个生产调用类的 2 处生成、7 处格式校验，以及现有两项真实规则测试一起迁移；旧类与旧测试路径删除。校验名称明确只检查格式，交易查询、客户归属、回调验签和数据库唯一性继续由原拥有者负责。

聚焦两项测试和 `pnpm test:server` 全部 821 项通过，生产与测试源码编译通过；方法体与基线保持，旧运行时引用、文档格式及 diff 检查通过。未运行 Docker 集成或浏览器验证。完整契约与证据见 [第 15 项实施记录](payment-transaction-number-design.md)。用户已要求本地提交，不推送；提交记录以 Git 历史为准。

## BigDecimal 与金额规则 · 第 17 项待办

用户要求在进入第 16 项前先盘点全部 BigDecimal 与金额字段的整数位、小数位、上下限和特殊规则，并登记统一管理方向。本轮仅完成静态盘点与待办记录，不改变代码、现有数值范围、舍入或传输契约。

见 [业务规则与边界表](decimal-amount-inventory.md) 和 [完整字段索引](decimal-amount-field-index.md)：区分数据库容量、输入约束、计算舍入、JSON 与页面展示，覆盖 SQL 全部 27 个 DECIMAL 列。六位精确存储已由 ADR-0036 确认；整数提现、两位业务输入、六位实际付款、四位 Provider 协议、比例端点、聚合结果等分别说明。

新增第 17 项“BigDecimal 与金额规则统一管理”，待设计、待实施：复用现有权威规则，消除边界与格式的分散重复；特殊字段必须记录理由、拥有者、适用入口和验证方式。不得把统一管理等同于统一两位小数、统一100%上限或统一舍入。编号保留第 16 项原有位置，讨论顺序先依据本次盘点明确规则。未提交、未推送。

金额统一设计已修订为 [第16/17项联合方案第2版](unified-money-design.md)：用户明确采用decimal.js；金额与比例都由后端BigDecimal运算、Vo注解输出string，前端string接收/编辑/提交、Decimal计算。撤销前版比例number和自写BigInt算术建议，16/17重合字段按完整链路同步交付。平台金额固定两位、providerAmount独立保留外部事实；业务舍入归完整职责。标准15同步修订为v1.5，历史第08项rate:number保留为基线事实。入账舍入、零额付款和迁移政策仍需定稿，未修改业务代码。

进一步的 [逐文件设计](money-file-design.md) 已列出八个后端文件及Admin/Mobile消费者的具体方法去留。新增事实：人工完成充值也允许最多六位外部付款，须进入providerAmount链；原始String Dto保留语法证据，不能仅为Java类型一致丢掉原文本校验。两项作为待确认的具体设计，尚未实施。

用户随后明确撤销Amount Rules方向。[简化金额辅助设计](money-file-design.md)取代旧逐文件方案：删除FinancialAmountRules、DecimalRules、DepositAmountRules、WithdrawalAmountRules、ProviderAmountFormatter；只保留一个DecimalUtils，提供默认两位常量和两个小数位校验重载。其余直接使用BigDecimal/decimal.js；少量特殊格式在实际使用处处理，不再抽全局规则工具。联合计划已同步到第3版，运行时代码未修改。

用户进一步明确给DecimalUtils增加四种无损格式调用：format/toPlainString各支持指定或默认两位；前后端都提供。见[完整代码与调用前后](decimal-utils-design.md)。后端建议放common-core供序列化器使用；前端先校验有效小数再格式化，拒绝舍入，Decimal对象不保留尾零的语言差异已注明。联合方案同步第4版，仅设计文档，未实施。

## 第16/17项实施 spec · 待确认执行

本轮全部讨论已合并为[唯一主spec](unified-money-design.md)，工具完整代码由[代码附件](decimal-utils-design.md)维护，逐文件和基线盘点作为附件。最终工具含默认两位常量、两种精度校验及format/toPlainString/toTrimmedString的六种格式调用；删除五个旧规则类，金额和比例统一BigDecimal/Vo注解string/前端string/decimal.js。

主spec列明23个普通金额列收窄到19,2，1个外部商户余额保留23,6，3个比例列保持5,2，另加provider_amount；这些外部事实特例须随spec确认，不能默认为全平台仍用六位。还包含依赖、完整字段链、付款幂等、人工补录、数据预检、验证与文件清理。

P1入账舍入、P2赠金/累计/返佣基数、P3零入账付款处理已向用户提问，尚待答案；本轮整理不是实施授权，运行时代码、DDL、依赖和真实数据均未修改。收到政策选择并确认spec后才执行。

P1已由用户确认：每笔唯一Collection付款独立HALF_UP到两位，原始providerAmount与amount同时保留，重复回调复用已保存结果。主spec与词汇已同步；当前进入P2业务基数讨论，P3零额付款尚未决定，仍未授权实施。

P2已由用户确认：赠金门槛、Deposit.paidAmount、Customer.depositTotal和返佣基数统一使用两位amount；providerAmount不参与上述平台基数计算。主spec与词汇已同步。当前进入P3：必须明确零入账付款是否仍推进INITIAL成功状态，以及是否保留已充值/合格直推事实，不能仅写“零额不返佣”便隐含决定资格。

P3已由用户明确采用推荐：保存外部正付款与0.00入账结果，不补成0.01，不创建零额资金流水或奖励，成功状态及首次充值/合格直推资格按原逻辑推进。只有Work收益保留最低0.01。主spec已定稿P1/P2/P3，并列明只放宽Collection子交易零额CHECK、Transfer与资金流水仍为正数；当前等待最终执行确认，尚未修改运行时代码、依赖、DDL或数据。

## 后续工作

标准 v1.5 已按本轮类型决定更新；总纲第 01–15 项已本地提交且未推送，第 15 项提交为1971d460。第16/17项已联合设计，当前进行计划定稿，尚未实施运行时迁移。第08项是历史基线，其rate:number契约会按本轮已确认的string方向同步调整。其余候选继续按标准逐项复评。提交记录以 Git 历史为准。当前本地工作区的两份参考报告为：

- 新版复评：`docs/.tmp/architecture-review-20260907-071117.html`，记录统计批次的实施与验证状态。
- 重构总纲：`docs/.tmp/architecture-refactoring-overview-20260907.html`，已于 2026-09-11 按标准 v1.4 更新；沿用原文件名，保留有效方向，记录第 15 项支付交易号归属、命名与验证证据，并同步第 14 项提交状态。

这两份 HTML 按仓库现有忽略规则仅保存在本地，不随 Git 提交分发；正式标准与本文件可独立阅读，不依赖本地报告存在。

## 2026-09-11 · 第16/17项联合实施完成

按最终spec完成普通金额两位、原始providerAmount独立保存、金额/比例字符串传输和Decimal计算；五个旧Rules/Formatter类删除。补齐Image大小、Customer详情、nullable响应、Long ID查询和Team计数的实际类型链。ADR-0035/0036、Money指引和docs/.tmp总纲已同步。

标准测试、格式/lint/类型检查与两个前端构建通过。全量Server验证发现3个测试类仍使用六位预期/最小增量；修订后真实MySQL复验通过，应用启动验证通过，浏览器7个端到端流程通过。主spec第13节记录检查组合，不将首次失败的全量命令误标为通过。复评报告保存在docs/.tmp。

真实历史数据库未连接或迁移；脚本先只读预检再允许无损收窄。未提交、未推送。
