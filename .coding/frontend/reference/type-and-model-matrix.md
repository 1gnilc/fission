# 类型与模型矩阵

完整规则见 [`TYP-001` 至 `TYP-019`](../standard/04-types-models-nullability-and-constants.md)。

| 模型 | 所属边界 | 包含内容 | 不应包含 | 规则 |
| --- | --- | --- | --- | --- |
| API Resource | API 模块 | 传输资源的规范字段 | 页面状态、控件字段、通知 | `TYP-006`、`TYP-008` |
| Create Input | API 函数参数 | 从 Resource 排除只读字段 | 服务端 ID、创建时间 | `TYP-010`、`API-013` |
| Update Input | API 函数参数 | 可写字段和资源身份 | 含糊的任意可选字段 | `TYP-011`、`API-013`、`API-014` |
| Query Input | API 函数参数 | 分页与允许筛选字段 | 完整表格框架参数 | `API-008`、`API-011` |
| Form Model | 表单组件 | 控件需要的编辑状态和模式 | 服务端无关只读元数据 | `TYP-008`、`FRM-001` |
| Table Row Model | 查询适配边界 | Resource 加展示字段或稳定行键 | 回写服务端的派生字段 | `TYP-008`、`API-020` |
| Component Payload | 组件公共合同 | 打开、加载和保存所需数据 | 页面实例或全局临时状态 | `TYP-008`、`DRW-001` |
| Option Model | 共享组件 | label、value、disabled 等语义 | 具体 API 调用 | `NAM-007`、`CMP-003` |

## 类型选择

| 情况 | 推荐表达 | 规则 |
| --- | --- | --- |
| 对象形状 | `interface` | `TYP-004` |
| 联合或工具类型结果 | `type` | `TYP-004` |
| 未知外部输入 | `unknown` 后收窄 | `TYP-002` |
| 有限状态 | `as const` 集合派生联合 | `TYP-018`、`CON-001` |
| 穷尽映射 | `satisfies Record<Union, Value>` | `CON-002` |
| 局部展示扩展 | `extends Resource` 或交叉类型 | `TYP-009` |
| 操作请求 | `Pick`/`Omit`/`Partial` 派生 | `TYP-006` |
| 组件事件 | `defineEmits<{ success: [] }>()` 等明确合同 | `CMP-001` |

## 空值合同

| 表达 | 含义 | 使用注意 | 规则 |
| --- | --- | --- | --- |
| 必填字段 | 必须存在且有对应类型 | 不用默认空值伪造 | `TYP-012`、`VAL-013` |
| `property?: T` | 字段可能不存在 | 常用于部分响应或补丁 | `TYP-013` |
| `property: null \| T` | 字段存在且允许显式空 | 适用于完整更新 | `TYP-013` |
| `property?: null \| T` | 缺失和显式空均有合同 | 两种语义必须明确 | `TYP-013` |
| `[]` | 已加载但没有元素 | 集合默认形式 | `TYP-015` |
| `undefined` | 不提交或字段缺失 | 不等价于清空 | `TYP-012`、`API-014` |
| `null` | 显式清空 | 端点必须支持 | `TYP-012`、`API-014` |
| `''` | 控件空文本或协议允许空文本 | 提交前按合同转换 | `TYP-014` |
