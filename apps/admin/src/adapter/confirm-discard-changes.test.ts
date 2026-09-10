import { beforeEach, describe, expect, it, vi } from 'vitest';

import { confirmDiscardChanges } from './confirm-discard-changes';

const { confirm, translate } = vi.hoisted(() => ({
  confirm: vi.fn(),
  translate: vi.fn((key: string) => key),
}));

vi.mock('element-plus', () => ({
  ElMessageBox: { confirm },
}));

vi.mock('#/locales', () => ({
  $t: translate,
}));

describe('confirmDiscardChanges', () => {
  beforeEach(() => {
    confirm.mockReset();
    translate.mockReset().mockImplementation((key: string) => key);
  });

  it('allows closing without asking when nothing changed', async () => {
    await expect(confirmDiscardChanges(false)).resolves.toBe(true);
    expect(confirm).not.toHaveBeenCalled();
  });

  it('allows closing after discarding changes', async () => {
    confirm.mockResolvedValue(undefined);

    await expect(confirmDiscardChanges(true)).resolves.toBe(true);
    expect(confirm).toHaveBeenCalledOnce();
  });

  it('resolves default text using the translations at invocation time', async () => {
    confirm.mockResolvedValue(undefined);
    await confirmDiscardChanges(true);
    translate.mockImplementation((key) => `updated:${key}`);
    await confirmDiscardChanges(true);
    expect(confirm).toHaveBeenLastCalledWith(
      'updated:page.unsavedChanges.message',
      'updated:page.unsavedChanges.title',
      {
        cancelButtonText: 'updated:page.unsavedChanges.keepEditing',
        confirmButtonText: 'updated:page.unsavedChanges.discard',
        type: 'warning',
      },
    );
  });

  it.each(['cancel', 'close'])('blocks leaving after %s', async (action) => {
    confirm.mockRejectedValue(action);
    await expect(confirmDiscardChanges(true)).resolves.toBe(false);
    expect(confirm).toHaveBeenCalledOnce();
  });

  it.each([
    [
      undefined,
      'page.unsavedChanges.discard',
      'page.unsavedChanges.keepEditing',
    ],
    [{}, 'page.unsavedChanges.discard', 'page.unsavedChanges.keepEditing'],
    [
      { confirmButtonText: 'Leave' },
      'Leave',
      'page.unsavedChanges.keepEditing',
    ],
    [{ cancelButtonText: 'Stay' }, 'page.unsavedChanges.discard', 'Stay'],
    [{ confirmButtonText: 'Leave', cancelButtonText: 'Stay' }, 'Leave', 'Stay'],
  ])(
    'uses independent button defaults for %j',
    async (options, confirmButtonText, cancelButtonText) => {
      confirm.mockResolvedValue(undefined);
      await expect(confirmDiscardChanges(true, options)).resolves.toBe(true);
      expect(confirm).toHaveBeenCalledWith(
        'page.unsavedChanges.message',
        'page.unsavedChanges.title',
        { confirmButtonText, cancelButtonText, type: 'warning' },
      );
    },
  );
});
