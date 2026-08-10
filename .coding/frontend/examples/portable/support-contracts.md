# 可迁移支持合同

本文件定义离线案例使用的最小语义角色。目标项目应映射到已有框架或公共组件，不要求照搬实现，遵循 `ENG-005` 至 `ENG-008`。

## 分页和请求

```ts
export interface PageParams {
  currentPage?: number;
  pageSize?: number;
}

export interface PageResult<T> {
  currentPage: number;
  list: T[];
  pageSize: number;
  totalCount: number;
}

export interface RequestClient {
  get<T>(path: string, options?: { params?: object }): Promise<T>;
  post<T>(path: string, data?: object): Promise<T>;
}

// 应用只提供一个配置好认证、语言、解包和通用错误处理的实例。
export declare const requestClient: RequestClient;
```

资源 API 案例依赖以上合同，参见 `API-001` 至 `API-006`、`API-024`。

## 本地化和反馈

```ts
export type MessageParams = Record<string, boolean | number | string>;

export declare function t(key: string, params?: MessageParams): string;

export interface Notify {
  error(message: string): void;
  success(message: string): void;
  warning(message: string): void;
}

export declare const notify: Notify;

// confirm 只用 rejected Promise 表示用户取消，不承载网络请求。
export declare function confirmAction(
  message: string,
  title: string,
): Promise<void>;
```

## 表单

```ts
export interface ValidationResult {
  valid: boolean;
}

export interface FormApi<T extends object> {
  getValues(): Promise<T>;
  reset(): Promise<void>;
  setValues(values: T, emitChange: boolean): Promise<void>;
  validate(): Promise<ValidationResult>;
}

export interface FormSchema<
  T extends object,
  AuxiliaryField extends string = never,
> {
  component: string;
  fieldName: AuxiliaryField | Extract<keyof T, string>;
  hide?: boolean;
  label?: string;
  rules?: unknown;
}

// 目标项目应映射为所属表单框架的“去除首尾空白后必填”规则。
export declare function trimmedRequiredRule(message: string): unknown;

export declare function useForm<T extends object>(options: {
  schema: Array<FormSchema<T>>;
}): readonly [unknown, FormApi<T>];
```

## Drawer

```ts
export interface DrawerApi<Payload> {
  close(): Promise<void>;
  getData(): Payload;
  lock(): void;
  open(): void;
  setData(data: Payload): DrawerApi<Payload>;
  setTitle(title: string): void;
  unlock(): void;
}

export interface DrawerOptions {
  onBeforeClose?(): boolean | Promise<boolean>;
  onConfirm?(): Promise<void>;
  onOpenChange?(open: boolean): Promise<void>;
}

export declare function useDrawer<Payload>(
  options: DrawerOptions,
): readonly [unknown, DrawerApi<Payload>];
```

## 表格

```ts
export interface GridQueryContext {
  page: { currentPage: number; pageSize: number };
}

export interface GridQueryResult<Row> {
  list: Row[];
  total: number;
}

export interface GridApi {
  query(): Promise<void>;
}

export interface GridColumn<Row> {
  field: Extract<keyof Row, string> | 'operation';
  minWidth?: number;
  slots?: { default: string };
  title: string;
  width?: number;
}

export declare function useGrid<Row>(options: {
  columns: Array<GridColumn<Row>>;
  keyField: keyof Row;
  query(
    context: GridQueryContext,
    filters: Record<string, unknown>,
  ): Promise<GridQueryResult<Row>>;
}): readonly [unknown, GridApi];
```

## 未保存确认和框架调度

```ts
export declare function deepEqual(left: unknown, right: unknown): boolean;
export declare function nextRender(): Promise<void>;

export async function confirmDiscardChanges(changed: boolean) {
  if (!changed) return true;
  try {
    await confirmAction(t('common.unsaved.message'), t('common.unsaved.title'));
    return true;
  } catch {
    return false;
  }
}
```

此处 `catch` 合法，因为合同明确 rejected Promise 只表示用户取消，参见 `ERR-005`、`ERR-006`。
