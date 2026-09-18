/* eslint-disable vue/one-component-per-file -- Inline stubs keep the import Drawer workflow self-contained. */
import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import { MAX_PAYMENT_BANK_IMPORT_FILE_BYTES } from '../payment-bank/import';
import PaymentBankImport from '../payment-bank/modules/import.vue';

const runtime = vi.hoisted(() => ({
  api: {
    FinanceApi: {
      PaymentProviders: ['nekpay', 'watchpay', 'suppay', 'shpay'] as const,
    },
    importPaymentBanks: vi.fn(),
  },
  confirmClose: vi.fn(),
  drawerApi: {
    close: vi.fn(),
    getData: vi.fn(),
    lock: vi.fn(),
    setState: vi.fn(),
    unlock: vi.fn(),
  },
  drawerOptions: undefined as Record<string, any> | undefined,
  messages: { error: vi.fn(), success: vi.fn() },
}));

vi.mock('#/api', () => runtime.api);
vi.mock('#/locales', () => ({
  $t: (key: string, params?: Record<string, unknown>) =>
    params ? `${key}:${JSON.stringify(params)}` : key,
}));
vi.mock('#/views/system/components/dirty', () => ({
  confirmDrawerClose: runtime.confirmClose,
}));

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    useVbenDrawer: (options: Record<string, any>) => {
      runtime.drawerOptions = options;
      const Drawer = defineComponent({
        setup(_props, { slots }) {
          return () =>
            h('section', [
              slots.default?.(),
              h(
                'button',
                {
                  'data-test': 'drawer-confirm',
                  onClick: () => options.onConfirm?.(),
                },
                'confirm',
              ),
            ]);
        },
      });
      return [Drawer, runtime.drawerApi];
    },
  };
});

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  const SlotContainer = defineComponent({
    props: {
      label: { default: undefined, type: String },
      title: { default: undefined, type: String },
    },
    setup(props, { slots }) {
      return () => h('div', [props.title, props.label, slots.default?.()]);
    },
  });
  const Select = defineComponent({
    props: { ariaLabel: { type: String, default: '' } },
    emits: ['update:modelValue'],
    setup(props, { emit, slots }) {
      return () =>
        h('div', [
          h(
            'button',
            {
              'data-test': props.ariaLabel ? 'select-mode' : 'select-provider',
              onClick: () =>
                emit(
                  'update:modelValue',
                  props.ariaLabel ? 'overwrite' : 'suppay',
                ),
            },
            'select provider',
          ),
          slots.default?.(),
        ]);
    },
  });
  return {
    ElAlert: SlotContainer,
    ElButton: SlotContainer,
    ElDescriptions: SlotContainer,
    ElDescriptionsItem: SlotContainer,
    ElMessage: runtime.messages,
    ElOption: SlotContainer,
    ElSelect: Select,
  };
});

function drawerOptions() {
  if (!runtime.drawerOptions) throw new Error('Drawer options are missing');
  return runtime.drawerOptions;
}

async function assignFile(wrapper: ReturnType<typeof mount>, file: File) {
  const input = wrapper.find('input[type="file"]');
  Object.defineProperty(input.element, 'files', {
    configurable: true,
    value: [file],
  });
  await input.trigger('change');
}

async function selectFile(
  wrapper: ReturnType<typeof mount>,
  content: string,
  name = 'banks.csv',
) {
  const file = new File([content], name, { type: 'text/csv' });
  await assignFile(wrapper, file);
  await flushPromises();
}

describe('payment bank import Drawer', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.drawerOptions = undefined;
    runtime.drawerApi.close.mockResolvedValue(undefined);
    runtime.confirmClose.mockResolvedValue(true);
    runtime.api.importPaymentBanks.mockResolvedValue({
      createdCount: 2,
      mergedCount: 0,
      unchangedCount: 0,
    });
  });

  it('parses rows, displays the count, and submits the selected provider', async () => {
    const wrapper = mount(PaymentBankImport);
    await drawerOptions().onOpenChange(true);
    await selectFile(
      wrapper,
      'Bank Code,Name\nNGR044,Access Bank\nNGR058,GTBank\n,',
    );
    await wrapper.find('[data-test="select-provider"]').trigger('click');

    expect(wrapper.text()).toContain(
      'page.finance.paymentBank.messages.parsedCount:{"count":2}',
    );
    expect(wrapper.text()).toContain('page.finance.paymentProviders.suppay');

    await wrapper.find('[data-test="drawer-confirm"]').trigger('click');
    await flushPromises();

    expect(runtime.api.importPaymentBanks).toHaveBeenCalledWith({
      mode: 'normal',
      banks: [
        { bankCode: 'NGR044', name: 'Access Bank' },
        { bankCode: 'NGR058', name: 'GTBank' },
      ],
      provider: 'suppay',
    });
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('submits overwrite mode and resets it on reopening', async () => {
    const wrapper = mount(PaymentBankImport);
    await drawerOptions().onOpenChange(true);
    await selectFile(wrapper, 'Bank Code,Name\n001,Access Bank');
    await wrapper.find('[data-test="select-mode"]').trigger('click');
    expect(wrapper.text()).toContain('page.finance.paymentBank.overwriteHint');
    await drawerOptions().onConfirm();
    expect(runtime.api.importPaymentBanks).toHaveBeenCalledWith({
      mode: 'overwrite',
      provider: 'nekpay',
      banks: [{ bankCode: '001', name: 'Access Bank' }],
    });
    await drawerOptions().onOpenChange(true);
    await selectFile(wrapper, 'Bank Code,Name\n001,Access Bank');
    await drawerOptions().onConfirm();
    expect(runtime.api.importPaymentBanks).toHaveBeenLastCalledWith({
      mode: 'normal',
      provider: 'nekpay',
      banks: [{ bankCode: '001', name: 'Access Bank' }],
    });
  });

  it('filters blank rows but blocks a row with only one populated column', async () => {
    const wrapper = mount(PaymentBankImport);
    await drawerOptions().onOpenChange(true);
    await selectFile(wrapper, 'NGR044,Access Bank\n,\nNGR058,');

    expect(wrapper.text()).toContain(
      'page.finance.paymentBank.messages.incompleteRows:{"rows":"3"}',
    );
    await wrapper.find('[data-test="drawer-confirm"]').trigger('click');
    await flushPromises();

    expect(runtime.api.importPaymentBanks).not.toHaveBeenCalled();
  });

  it('rejects unsupported files before parsing', async () => {
    const wrapper = mount(PaymentBankImport);
    await drawerOptions().onOpenChange(true);
    await selectFile(wrapper, 'NGR044,Access Bank', 'banks.txt');

    expect(wrapper.text()).toContain(
      'page.finance.paymentBank.messages.fileTypeInvalid',
    );
    expect(runtime.api.importPaymentBanks).not.toHaveBeenCalled();
  });

  it('rejects an oversized spreadsheet before reading it', async () => {
    const wrapper = mount(PaymentBankImport);
    await drawerOptions().onOpenChange(true);
    const file = new File(['small'], 'banks.xlsx');
    const readFile = vi.fn();
    Object.defineProperties(file, {
      arrayBuffer: { value: readFile },
      size: { value: MAX_PAYMENT_BANK_IMPORT_FILE_BYTES + 1 },
    });

    await assignFile(wrapper, file);

    expect(wrapper.text()).toContain(
      'page.finance.paymentBank.messages.fileTooLarge',
    );
    expect(readFile).not.toHaveBeenCalled();
  });

  it('explains that a spreadsheet is required before submission', async () => {
    const wrapper = mount(PaymentBankImport);
    await drawerOptions().onOpenChange(true);

    await drawerOptions().onConfirm();

    expect(wrapper.text()).toContain(
      'page.finance.paymentBank.messages.selectFileRequired',
    );
    expect(runtime.api.importPaymentBanks).not.toHaveBeenCalled();
  });

  it('keeps parsed data available after an import failure', async () => {
    runtime.api.importPaymentBanks
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce({
        createdCount: 1,
        mergedCount: 0,
        unchangedCount: 0,
      });
    const wrapper = mount(PaymentBankImport);
    await drawerOptions().onOpenChange(true);
    await selectFile(wrapper, 'NGR044,Access Bank');

    await expect(drawerOptions().onConfirm()).rejects.toThrow('network');
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();

    await drawerOptions().onConfirm();
    expect(runtime.api.importPaymentBanks).toHaveBeenCalledTimes(2);
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toHaveLength(1);

    runtime.confirmClose.mockClear();
    expect(await drawerOptions().onBeforeClose()).toBe(true);
    expect(runtime.confirmClose).not.toHaveBeenCalled();
  });

  it('only warns about closing after the import input has changed', async () => {
    const wrapper = mount(PaymentBankImport);
    await drawerOptions().onOpenChange(true);

    expect(await drawerOptions().onBeforeClose()).toBe(true);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(false);

    runtime.confirmClose.mockResolvedValueOnce(false);
    await wrapper.find('[data-test="select-provider"]').trigger('click');

    expect(await drawerOptions().onBeforeClose()).toBe(false);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(true);

    runtime.confirmClose.mockResolvedValueOnce(true);
    expect(await drawerOptions().onBeforeClose()).toBe(true);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(true);
  });

  it('ignores a parse result that finishes after the Drawer was closed', async () => {
    const wrapper = mount(PaymentBankImport);
    await drawerOptions().onOpenChange(true);
    let resolveRead: ((value: ArrayBuffer) => void) | undefined;
    const delayedRead = new Promise<ArrayBuffer>((resolve) => {
      resolveRead = resolve;
    });
    const file = new File([], 'old.csv', { type: 'text/csv' });
    Object.defineProperty(file, 'arrayBuffer', {
      value: vi.fn(() => delayedRead),
    });

    await assignFile(wrapper, file);
    await drawerOptions().onOpenChange(false);
    await drawerOptions().onOpenChange(true);
    resolveRead?.(new TextEncoder().encode('OLD,Old Bank').buffer);
    await flushPromises();

    expect(wrapper.text()).not.toContain(
      'page.finance.paymentBank.messages.parsedCount',
    );
    await drawerOptions().onConfirm();
    expect(runtime.api.importPaymentBanks).not.toHaveBeenCalled();
  });
});
