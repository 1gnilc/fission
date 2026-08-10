# 表单工作流测试

该案例使用 Vitest 风格伪代码验证失败后保留输入并允许重试，遵循 `TST-004`、`TST-014`、`TST-016`。

```ts
import { beforeEach, describe, expect, it, vi } from 'vitest';

interface CatalogItemForm {
  description: string;
  name: string;
  status: 'ACTIVE' | 'INACTIVE';
}

function createSubmitWorkflow(dependencies: {
  createItem: (values: CatalogItemForm) => Promise<unknown>;
  drawer: {
    close(): Promise<void>;
    lock(): void;
    unlock(): void;
  };
  emitSuccess(): void;
  form: {
    getValues(): Promise<CatalogItemForm>;
    validate(): Promise<{ valid: boolean }>;
  };
}) {
  return {
    async onConfirm() {
      const { valid } = await dependencies.form.validate();
      if (!valid) return;

      const values = await dependencies.form.getValues();
      dependencies.drawer.lock();
      try {
        await dependencies.createItem(values);
        dependencies.emitSuccess();
        await dependencies.drawer.close();
      } finally {
        dependencies.drawer.unlock();
      }
    },
  };
}

const createCatalogItem = vi.fn();
const drawerApi = {
  close: vi.fn(),
  lock: vi.fn(),
  unlock: vi.fn(),
};
const emitSuccess = vi.fn();
const formApi = {
  getValues: vi.fn(),
  reset: vi.fn(),
  validate: vi.fn(),
};
const drawerOptions = createSubmitWorkflow({
  createItem: createCatalogItem,
  drawer: drawerApi,
  emitSuccess,
  form: formApi,
});

describe('catalog item form workflow', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    drawerApi.close.mockResolvedValue(undefined);
    formApi.validate.mockResolvedValue({ valid: true });
    formApi.getValues.mockResolvedValue({
      description: 'Retry input',
      name: 'Portable item',
      status: 'ACTIVE',
    });
  });

  it('keeps failed input editable and permits retry', async () => {
    createCatalogItem.mockRejectedValueOnce(new Error('timeout'));

    await expect(drawerOptions.onConfirm()).rejects.toThrow('timeout');

    expect(drawerApi.lock).toHaveBeenCalledOnce();
    expect(drawerApi.unlock).toHaveBeenCalledOnce();
    expect(drawerApi.close).not.toHaveBeenCalled();
    expect(emitSuccess).not.toHaveBeenCalled();
    expect(formApi.reset).not.toHaveBeenCalled();

    createCatalogItem.mockResolvedValueOnce({ id: 'item-1' });
    await expect(drawerOptions.onConfirm()).resolves.toBeUndefined();

    expect(createCatalogItem).toHaveBeenCalledTimes(2);
    expect(createCatalogItem).toHaveBeenLastCalledWith({
      description: 'Retry input',
      name: 'Portable item',
      status: 'ACTIVE',
    });
    expect(drawerApi.unlock).toHaveBeenCalledTimes(2);
    expect(emitSuccess).toHaveBeenCalledOnce();
    expect(drawerApi.close).toHaveBeenCalledOnce();
  });
});
```

真实组件测试应从挂载组件或所属组合式函数获得相同工作流合同，不访问不可观察的私有实现细节，参见 `TST-001`、`TST-013`。
