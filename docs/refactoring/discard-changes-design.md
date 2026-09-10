# 未保存修改确认 · 第 14 项实施 spec

状态：2026-09-11。完整 spec 已获用户确认并实施，可选按钮配置、全部调用与文案迁移已完成，已通过验证；用户已要求本地提交，不推送，提交记录以 Git 历史为准。证据见 [实施记录](review-notes.md#未保存修改确认--第-14-项实施记录)。

依据：[重构标准](standards.md) 第 8–11、18–20 条。确认交互属于 Admin 应用的公共 UI 能力；各 feature 继续拥有自己的修改判定与保存规则。

## 公共入口与职责

将 `views/system/components/dirty.ts` 中的能力移至 `apps/admin/src/adapter/confirm-discard-changes.ts`，以 `confirmDiscardChanges` 表达实际行为。该文件是 Admin 对 Element Plus 确认交互的应用级适配，放在现有 UI adapter 目录；不作为跨应用纯工具，不增加 Vue hook 或包装类。

```ts
export async function confirmDiscardChanges(
  hasUnsavedChanges: boolean,
  options?: {
    confirmButtonText?: string;
    cancelButtonText?: string;
  },
): Promise<boolean>;
```

- `hasUnsavedChanges` 为 `false` 时，直接返回 `true`，不显示确认框。
- 有未保存修改时，通过现有 `ElMessageBox.confirm` 显示 warning 确认框，保留现有标题与正文。
- 确认放弃返回 `true`；取消或关闭时返回 `false`，沿用现有确认结果处理。
- helper 不计算 dirty，不重置表单，不关闭 Drawer，不执行路由跳转或保存。

## 可选 options

`options` 本身可省略，内部两个字段也分别可省略。按字段独立提供默认值：

| 字段                | 默认中文 | 默认英文        |
| ------------------- | -------- | --------------- |
| `confirmButtonText` | 放弃修改 | Discard changes |
| `cancelButtonText`  | 继续编辑 | Keep editing    |

未提供的字段使用当前语言的默认文案；只覆盖一项不影响另一项。默认值在每次调用时从所属语言资源读取。传入值是实际显示文本，自定义文案由调用方使用自己的语言资源提供。

```ts
await confirmDiscardChanges(dirty.value);
await confirmDiscardChanges(dirty.value, {});
await confirmDiscardChanges(dirty.value, {
  confirmButtonText: $t('feature.leaveWithoutSaving'),
});
await confirmDiscardChanges(dirty.value, {
  cancelButtonText: $t('feature.continueEditing'),
});
```

示例中的 feature key 仅说明调用方式，不新增这些项目语言键。本轮所有现有入口均使用默认按钮；可选配置是用户明确要求的接口能力，不为演示配置制造页面差异。配置范围仅包括两个按钮文本，不开放完整 Element Plus options，也不新增标题、正文、回调等参数。

## 迁移范围

- 迁移当前 26 个 `confirmDrawerClose` 生产调用者，涉及 System、Customer、Content、Finance、Market。
- About Us、注册设置、客服设置三处同内容的内联确认改用公共入口。
- Payment、Withdrawal、Work、Referral Level 四个设置页改用公共入口，删除其 `confirm-setting-page-leave.ts` 包装。
- Finance Referral Tier 页撤掉内联确认，改用公共入口。
- 合计 26 个 Drawer 调用者、8 个路由页面。后一组中的五页此前使用 Element 默认确认／取消按钮，按用户已采用的建议统一为放弃修改／继续编辑。

调用形态：

```ts
onBeforeRouteLeave(() => confirmDiscardChanges(dirty.value));

// News 的实际修改判定继续留在该 feature。
async onBeforeClose() {
  if (saved.value) return true;
  return confirmDiscardChanges(
    !isEqual(await formApi.getValues(), initialFields.value) ||
      !isEqual(variants.value, initialVariants.value),
  );
}
```

保留 News 普通字段与语言 variants 的共同判定、Checklist 去重排序后的比较、Setting 初始快照与成功保存后的重置，以及各页 saved、loading、saving 和上传状态。继续使用 `useVbenDrawer.onBeforeClose` 与 `onBeforeRouteLeave`，不新增统一 dirty Store、Drawer wrapper、路由注册器或框架机制。

## 文案与旧实现清理

将四个共同文案从 `page.rbacCommon` 移至 `page.unsavedChanges`：`unsavedConfirm → message`、`unsavedTitle → title`、`discard → discard`、`keepEditing → keepEditing`。中英文值保持；新默认按钮按当前语言读取。

同步全部实际引用、导入、测试名称与 mock 路径，删除旧 `dirty.ts`、`confirmSettingPageLeave` 及重复内联确认实现，不保留旧导出别名或重复文案。原 helper 测试迁至新文件所属位置。删除、审批、支付等其他业务确认，以及 Mobile 确认流程，不在本项范围内。

## 验收与交付

- 真实 helper 验证无修改不询问、确认允许、取消阻止，以及 options 省略／空对象时的默认按钮、单项覆盖和双项覆盖。仅 mock 外部 MessageBox 的用户选择与捕获调用参数，不 mock helper 自己的处理。
- 复用 About Us 和 Setting 的现有页面工作流测试，证明路由接线、取消保留与保存后直接离开；保留 Drawer workflow 对页面修改判定的现有证据，迁移其 mock 路径。此类 mock 测试不能替代真实 helper 的确认语义证据。
- 检查五页默认按钮文案已按确认方向统一、共同文案引用无残留。框架关闭行为已有权威测试，不逐页增加同义生命周期测试。
- 运行仓库 format／lint、Admin typecheck、Admin 全量测试及必要构建；确认最终 diff 没有其他业务改动。
- HTTP、权限、Menu、Button Menu、角色归属、保存规则和数据契约保持，无 Admin 访问范围变化。
- 更新实施记录和 `docs/.tmp/architecture-refactoring-overview-20260907.html`；无新增领域术语，不新增 CONTEXT 词条或 ADR。实施后不自动提交或推送。
