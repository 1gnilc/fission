# API 合同矩阵

完整规则见 [`API-001` 至 `API-025`](../standard/06-api-contracts-and-data-transformation.md)。

| 操作 | 输入类型 | 返回类型 | 页面责任 | 规则 |
| --- | --- | --- | --- | --- |
| 分页查询 | `PageParams & Filters` | `PageResult<Resource>` | 映射 `{ list, total }` | `API-008`、`API-009` |
| 列表查询 | `Partial<Pick<Resource, ...>>` | `Resource[]` | 关闭分页 | `API-005`、`API-010` |
| 详情查询 | 资源身份 | `Resource` 或明确可空 | 映射 Form/View Model | `API-020`、`API-025` |
| 创建 | `Omit<Resource, ReadonlyFields>` | 规范创建结果 | 成功后刷新 | `API-013`、`API-017` |
| 完整更新 | 可写字段 + 身份 | 规范更新结果 | 提交全部可写状态 | `API-013`、`API-014` |
| 部分更新 | `Partial<Writable> & Identity` | 规范更新结果 | 只提交补丁字段 | `API-014` |
| 删除 | 资源身份 | `null`/`void` 或规范结果 | 确认、提示、刷新 | `API-017`、`ERR-014`、`SEC-006` |
| 关系保存 | 身份 + ID 集合 | `null`/`void` 或规范结果 | 明确空集合与顺序语义 | `API-016` |

## 边界选择

| 需求               | 所属位置           | 规则                 |
| ------------------ | ------------------ | -------------------- |
| 认证头、语言头     | 统一请求客户端     | `API-003`            |
| 通用错误分类       | 统一请求客户端     | `API-024`            |
| 动态路径编码       | 资源 API 函数      | `API-018`            |
| 分页结果转表格格式 | 页面查询适配       | `API-009`            |
| 空文本转 `null`    | 表单提交转换       | `API-019`、`VAL-006` |
| API 字段转展示字段 | Table Row 转换     | `API-020`            |
| 成功后刷新表格     | 页面事件           | `API-017`            |
| 显示成功通知       | 发起用户动作的组件 | `ERR-011`            |
