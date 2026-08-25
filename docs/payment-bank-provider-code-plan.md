以下是最终执行计划。本轮仍不修改代码，等待你的最终确认。

## 一、目标领域模型

### Payment Bank：银行身份

```text
nv_payment_bank
- id
- name
- symbol
- enabled
- create_time
- update_time
- del
```

删除：

```text
bank_code
channel_tags
```

`symbol` 是服务端派生字段：

```text
删除 Bank Name 中全部 ASCII 空格
→ 使用 Locale.ROOT 转成大写
```

示例：

```text
PATRICK GOLD    → PATRICKGOLD
PATRICK   GOLD  → PATRICKGOLD
patrick gold    → PATRICKGOLD
```

规则：

- `symbol` 不接受客户端输入。
- `symbol` 使用二进制排序规则并全局唯一。
- 标点符号和其他非空格字符保留。
- Bank Name 保存原值，不 trim、不压缩多个内部空格。
- 拒绝首尾空格、控制字符和非 ASCII 空白。
- Bank Name 更新时重新生成 Symbol，并重新检查唯一性。

### Payment Provider Bank Code：路由编码

```text
nv_payment_provider_bank_code
- id
- payment_bank_id
- provider
- bank_code
- create_time
- update_time
```

唯一约束：

```text
UNIQUE(payment_bank_id, provider)
UNIQUE(provider, bank_code)
```

当前确认编码按 Payment Provider 共享，不下沉到具体 Payment Channel。

## 二、删除 Channel Tags

全链路删除：

- `nv_payment_bank.channel_tags`
- `PaymentBankChannelTags`
- `PaymentBankBo/Dto/Vo/ImportDto.channelTags`
- Admin/Mobile TypeScript 中的 `channelTags`
- Payment Bank 表单、列表、导入页中的 Channel Tags
- 四套本地化文案和后端校验消息
- `TransferChannelOption.recommended`
- Withdrawal Channel 推荐分组逻辑
- Channel Tag 相关测试
- `CONTEXT.md` 中的 Channel Tag 术语

删除后职责明确：

```text
Provider Bank Code 映射 → 判断通道是否兼容
Payment Channel Priority → 决定兼容通道顺序
```

## 三、数据库与迁移

### 新结构

- 给 `nv_payment_bank` 增加非空 `symbol` 和唯一索引。
- 新建 `nv_payment_provider_bank_code`。
- `nv_withdrawal`：
  - 新增非空 `payment_bank_id`。
  - 保留 `bank_name` 快照。
  - 删除 `bank_code`。
- `nv_withdrawal_recipient_change_log`：
  - 新增 `before_payment_bank_id`、`after_payment_bank_id`。
  - 删除 before/after Bank Code。
  - 保留 before/after Bank Name。
- `nv_payment_transaction`：
  - 新增 `provider_bank_code`。
  - Collection 必须为空。
  - Transfer 必须非空。

### 现有数据迁移

按顺序执行：

1. 为所有现有 Payment Bank 生成 Symbol。
2. 若多个现有记录生成相同 Symbol，停止迁移并输出冲突清单。
3. 使用现有 Bank Code，为每个 Payment Bank 创建 NekPay 和 WatchPay 两条 Provider Code 映射。
4. 按旧 Bank Code 为历史 Withdrawal 回填 `payment_bank_id`。
5. 为历史 Transfer Payment Transaction 回填 `provider_bank_code`。
6. 无法匹配 Payment Bank 的 Withdrawal 或 Transaction 时停止迁移并输出清单。
7. 校验所有新约束。
8. 删除旧 `bank_code`、`channel_tags` 及其索引。

提供显式升级 SQL；不依赖 `CREATE TABLE IF NOT EXISTS` 修改现有数据库。

## 四、Payment Bank 深模块

新增：

- `PaymentProviderBankCodeBo`
- `PaymentProviderBankCodeDao`
- Provider Bank Code DTO/VO
- `PaymentBankRouting` 内部结果类型

Payment Bank 模块提供小接口：

```java
PaymentBankRouting requireRouting(Long paymentBankId);
```

调用方只使用：

```java
routing.supports(provider);
routing.requireProviderBankCode(provider);
```

数据库查询、映射缺失、唯一性和错误处理都隐藏在该模块中。其他模块不得直接访问 Provider Bank Code DAO。

同时：

- `PaymentBankBo` 删除 `bankCode/channelTags`，增加 `symbol`。
- `PaymentTransactionBo` 增加 `providerBankCode`。
- `TransferRecipient.bankCode` 重命名为 `providerBankCode`。
- Symbol 只读返回给 Admin，不进入写入 DTO。

## 五、Payment Bank 创建与更新

创建：

1. 校验 Bank Name。
2. 生成 Symbol。
3. 检查 Symbol 唯一性。
4. 校验 Provider Code 集合。
5. 事务内保存 Payment Bank 和全部 Provider Code。

更新：

1. 锁定 Payment Bank。
2. Bank Name 变化时重新计算 Symbol。
3. 检查 Symbol 冲突。
4. 完整替换 Provider Code 集合。
5. 任意 `(provider, bankCode)` 冲突时整次回滚。

约束：

- Enabled Payment Bank 至少需要一个 Provider Bank Code。
- Disabled Payment Bank 允许暂时没有映射。
- 同一个 Payment Bank 在同一个 Provider 下最多一个 Code。

## 六、按 Symbol 导入

导入格式改成批次级 Provider：

```json
{
  "provider": "suppay",
  "banks": [
    {
      "name": "Access Bank",
      "bankCode": "044"
    }
  ]
}
```

不再接收 `channelTags`。

处理流程：

1. 校验 Provider、Bank Name、Bank Code 和行数。
2. 为每行生成 Symbol。
3. 按 Symbol 对批次分组。
4. 同一 Symbol、同一 Provider 出现不同 Code 时拒绝整批。
5. 使用 `FOR UPDATE` 按 Symbol 查找 Payment Bank。
6. Symbol 不存在：
   - 使用传入 Bank Name 原值创建 Payment Bank。
   - 保存 Symbol。
   - 默认 Enabled。
   - 创建 Provider Bank Code。
7. Symbol 已存在：
   - 保留已有 Bank Name、Symbol 和 Enabled。
   - 不覆盖展示名称。
   - Provider Code 不存在则新增。
   - Provider Code 相同则保持不变。
   - 同一 Provider 已有不同 Code 时拒绝，不静默更新。
8. Provider Code 已属于另一个 Payment Bank 时拒绝整批。

统计语义：

- `createdCount`：新建 Payment Bank。
- `mergedCount`：现有银行新增 Provider Bank Code。
- `unchangedCount`：Provider Bank Code 已存在且完全相同。

## 七、Withdrawal Recipient

Customer Withdrawal Account 已使用 `paymentBankId`，继续沿用。

修改 Admin Recipient：

```text
删除 bankCode
删除 bankName
新增 paymentBankId
```

Admin 从 Payment Bank 下拉框选择银行。

后端：

- 根据 `paymentBankId` 加载 Payment Bank。
- Bank Name 由后端读取并快照。
- 客户端不能自由提交 Bank Name 或 Provider Bank Code。
- Recipient Change Log 保存 Payment Bank ID 和 Bank Name 前后值。

Withdrawal 最终保存：

```text
paymentBankId
bankName
accountHolder
accountNumber
```

## 八、兼容 Payment Channel 查询

查询 Transfer Channel Options：

```text
Withdrawal.paymentBankId
→ 查询该银行的 Provider Bank Code 映射
→ 得到支持的 Payment Providers
→ 查询这些 Provider 下 Enabled Payment Channels
→ Priority DESC
→ Payment Channel ID ASC
```

不再产生 recommended/non-recommended 分组。

当前工作树已有 Payment Channel Priority 改动，执行时保留该实现，只移除 Channel Tag 分组并在排序前增加兼容过滤。

## 九、Transfer Attempt 快照

创建 Attempt 时：

```text
Withdrawal.paymentBankId
→ Payment Channel.provider
→ requireProviderBankCode(provider)
→ PaymentTransaction.providerBankCode
→ TransferRecipient.providerBankCode
→ Provider 请求
```

规则：

- 缺少映射时在 Provider I/O 前失败。
- Provider Bank Code 在 Attempt 创建时冻结。
- 同一 Attempt 重试始终使用 Payment Transaction 快照。
- 映射修改不影响已有 Attempt。
- 后续新 Attempt 使用最新映射。

## 十、Admin 与 Mobile

Admin：

- Payment Bank 表单维护 Provider Code 列表。
- Payment Bank 列表展示 Symbol 和各 Provider Code。
- Import 增加 Provider 选择，删除 Channel Tags。
- Withdrawal Recipient 改为 Payment Bank 选择器。
- Transfer Channel 只展示兼容通道。
- 删除 Recommended 标记和相关列。

Mobile：

- 继续提交 `paymentBankId`。
- Payment Bank、Withdrawal Account 和 Withdrawal 只展示 Bank Name。
- 删除单一 Bank Code 和 Channel Tags 的 API 类型与页面展示。

## 十一、文档

新增 ADR，记录：

- Bank Identity 与 Provider Bank Code 分离。
- Symbol 生成和合并规则。
- Provider Bank Code 唯一约束。
- Transfer Attempt 快照时点。
- 删除 Channel Tags 的原因。
- Compatibility 与 Priority 的职责。

更新：

- [Customer Platform Context](/Volumes/fc/fission/fission/apps/mobile/CONTEXT.md)
- [Admin Context](/Volumes/fc/fission/fission/apps/admin/CONTEXT.md)
- 数据库部署说明
- Payment Bank Import 文档

## 十二、测试与验证

后端与数据库：

- Symbol 大小写、多空格和冲突。
- 导入按 Symbol 创建、合并、不变及整批回滚。
- Provider Code 两组唯一约束。
- Enabled Payment Bank 无映射时拒绝。
- 无映射 Provider 的 Channel 不进入 Options。
- Priority 与 ID 排序。
- Claim 在 I/O 前拒绝缺失映射。
- Attempt 快照和重试不变性。
- 新 Attempt 使用最新映射。
- Recipient 只能选择 Payment Bank。
- 数据迁移重复 Symbol、未匹配 Withdrawal 和历史 Transaction 失败路径。
- Channel Tags 完整删除，无陈旧引用。

Admin/Mobile：

- Provider Code 表单和导入。
- Recipient Payment Bank 选择器。
- Channel Tags、Recommended 和全局 Bank Code 不再出现。
- Transfer Channel 兼容过滤。
- API 类型及本地化回归。

验证命令：

- 相关后端快速测试。
- Admin/Mobile 定向测试与类型检查。
- `pnpm test`
- `pnpm verify:server` 完整数据库验证。

## 范围

本任务只完成：

```text
银行身份
≠
Provider 路由编码
```

以及 Channel Tags 的完整删除。

本任务暂不实现 Suppay Strategy；它是后续 Suppay 接入的前置改造。

当前工作树中的 Query Capability、Payment Channel Priority、Suppay 文档和环境配置改动都会保留，不覆盖、不回退。

请确认该最终计划。确认后我开始执行。
