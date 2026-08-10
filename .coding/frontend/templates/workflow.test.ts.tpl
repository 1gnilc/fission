import { beforeEach, describe, expect, it, vi } from 'vitest';

import Form from '../modules/form.vue';

// 使用目标项目现有 Vue 测试工具挂载 Form，并在公共边界 Mock API、表单和 Drawer。
describe('__RESOURCE_VARIABLE__ form workflow', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.formApi.validate.mockResolvedValue({ valid: true });
    runtime.formApi.getValues.mockResolvedValue({
      description: 'Retry input',
      name: 'Portable item',
      status: 'ACTIVE',
    });
  });

  it('keeps failed input editable and permits retry', async () => {
    const wrapper = mount(Form);
    runtime.api.create.mockRejectedValueOnce(new Error('timeout'));

    await expect(runtime.drawerOptions.onConfirm()).rejects.toThrow('timeout');
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();
    expect(wrapper.emitted('success')).toBeUndefined();

    runtime.api.create.mockResolvedValueOnce({ id: 'item-1' });
    await expect(runtime.drawerOptions.onConfirm()).resolves.toBeUndefined();

    expect(runtime.api.create).toHaveBeenCalledTimes(2);
    expect(runtime.drawerApi.unlock).toHaveBeenCalledTimes(2);
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toHaveLength(1);

    wrapper.unmount();
  });
});
