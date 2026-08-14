/* eslint-disable vue/one-component-per-file -- Inline stubs keep the resource workflow test self-contained. */
import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import CatalogPage from '../components/catalog-page.vue';

const runtime = vi.hoisted(() => ({
  accessCodes: [] as string[],
  api: {
    createDepositAmountOption: vi.fn(),
    createDepositChannel: vi.fn(),
    createWithdrawalAmountOption: vi.fn(),
    createWithdrawalBank: vi.fn(),
    getDepositAmountOptions: vi.fn(),
    getDepositChannel: vi.fn(),
    getDepositChannels: vi.fn(),
    getWithdrawalAmountOptions: vi.fn(),
    getWithdrawalBanks: vi.fn(),
    removeDepositAmountOption: vi.fn(),
    removeDepositChannel: vi.fn(),
    removeWithdrawalAmountOption: vi.fn(),
    removeWithdrawalBank: vi.fn(),
    updateDepositAmountOption: vi.fn(),
    updateDepositChannel: vi.fn(),
    updateWithdrawalAmountOption: vi.fn(),
    updateWithdrawalBank: vi.fn(),
  },
  confirm: vi.fn(),
  dialogBeforeClose: undefined as
    | ((done: () => void) => Promise<void>)
    | undefined,
  tableRowsKey: Symbol('tableRows'),
  validate: vi.fn(),
}));

vi.mock('#/api', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('@vben/utils', () => ({ formatDateTime: (value: string) => value }));

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    Page: defineComponent({
      name: 'FinanceCatalogPageStub',
      setup(_props, { slots }) {
        return () => h('main', slots.default?.());
      },
    }),
  };
});

vi.mock('element-plus', async () => {
  const { defineComponent, h, inject, provide, toRef } = await import('vue');
  const container = (name: string) =>
    defineComponent({
      name,
      setup(_props, { slots }) {
        return () => h('div', slots.default?.());
      },
    });
  const ElButton = defineComponent({
    name: 'ElButton',
    props: { disabled: Boolean, loading: Boolean },
    emits: ['click'],
    setup(props, { emit, slots }) {
      return () =>
        h(
          'button',
          {
            disabled: props.disabled || props.loading,
            onClick: () => emit('click'),
          },
          slots.default?.(),
        );
    },
  });
  const ElDialog = defineComponent({
    name: 'ElDialog',
    props: {
      beforeClose: { default: undefined, type: Function },
      modelValue: Boolean,
    },
    setup(props, { slots }) {
      runtime.dialogBeforeClose = props.beforeClose as
        | ((done: () => void) => Promise<void>)
        | undefined;
      return () =>
        props.modelValue
          ? h('section', [slots.default?.(), slots.footer?.()])
          : null;
    },
  });
  const ElForm = defineComponent({
    name: 'ElForm',
    setup(_props, { expose, slots }) {
      expose({ validate: runtime.validate });
      return () => h('form', slots.default?.());
    },
  });
  const ElInput = defineComponent({
    name: 'ElInput',
    inheritAttrs: false,
    props: {
      disabled: Boolean,
      modelValue: { default: '', type: String },
    },
    emits: ['update:modelValue'],
    setup(props, { attrs, emit }) {
      return () =>
        h('input', {
          ...attrs,
          disabled: props.disabled,
          value: props.modelValue,
          onInput: (event: Event) =>
            emit('update:modelValue', (event.target as HTMLInputElement).value),
        });
    },
  });
  const ElSwitch = defineComponent({
    name: 'ElSwitch',
    props: { modelValue: Boolean },
    emits: ['update:modelValue'],
    setup(props, { emit }) {
      return () =>
        h('input', {
          checked: props.modelValue,
          onChange: (event: Event) =>
            emit(
              'update:modelValue',
              (event.target as HTMLInputElement).checked,
            ),
          type: 'checkbox',
        });
    },
  });
  const ElTable = defineComponent({
    name: 'ElTable',
    props: { data: { default: () => [], type: Array } },
    setup(props, { slots }) {
      provide(runtime.tableRowsKey, toRef(props, 'data'));
      return () => h('div', slots.default?.());
    },
  });
  const ElTableColumn = defineComponent({
    name: 'ElTableColumn',
    props: { prop: { default: '', type: String } },
    setup(props, { slots }) {
      const rows = inject<{ value: Array<Record<string, unknown>> }>(
        runtime.tableRowsKey,
        { value: [] },
      );
      return () =>
        h(
          'div',
          rows.value.map((row) =>
            slots.default
              ? slots.default({ row })
              : h('span', String(props.prop ? row[props.prop] : '')),
          ),
        );
    },
  });
  return {
    ElAlert: container('ElAlert'),
    ElButton,
    ElDialog,
    ElForm,
    ElFormItem: container('ElFormItem'),
    ElInput,
    ElMessage: { success: vi.fn() },
    ElMessageBox: { confirm: runtime.confirm },
    ElSwitch,
    ElTable,
    ElTableColumn,
  };
});

function button(wrapper: ReturnType<typeof mount>, text: string) {
  const result = wrapper
    .findAll('button')
    .find((candidate) => candidate.text().includes(text));
  if (!result) throw new Error(`Missing button: ${text}`);
  return result;
}

describe('finance catalog resource workflow', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.accessCodes.length = 0;
    runtime.dialogBeforeClose = undefined;
    runtime.api.getWithdrawalBanks.mockResolvedValue([
      { code: 'BANK-CODE', id: '9', name: 'Original Bank', status: true },
    ]);
    runtime.api.updateWithdrawalBank.mockResolvedValue(undefined);
    runtime.confirm.mockResolvedValue(undefined);
    runtime.validate.mockResolvedValue(true);
  });

  it('keeps Bank code immutable and normalizes only editable display data', async () => {
    const wrapper = mount(CatalogPage, {
      props: { kind: 'withdrawal-bank' },
      global: {
        directives: {
          access: {
            mounted(_element, binding) {
              runtime.accessCodes.push(String(binding.value));
            },
          },
          loading: () => undefined,
        },
      },
    });
    await flushPromises();

    await button(wrapper, 'page.rbacCommon.edit').trigger('click');
    await flushPromises();
    const inputs = wrapper
      .findAll('input')
      .filter((input) => input.attributes('type') !== 'checkbox');
    expect(inputs).toHaveLength(2);
    expect(inputs[1]?.attributes('disabled')).toBeDefined();
    await inputs[0]?.setValue('  Updated   Bank  ');
    await button(wrapper, 'page.rbacCommon.save').trigger('click');
    await flushPromises();

    expect(runtime.api.updateWithdrawalBank).toHaveBeenCalledWith('9', {
      code: 'BANK-CODE',
      name: 'Updated Bank',
      status: true,
    });
    expect(runtime.accessCodes).toEqual(
      expect.arrayContaining([
        'finance:withdrawal-bank:create',
        'finance:withdrawal-bank:remove',
        'finance:withdrawal-bank:update',
      ]),
    );
    expect(wrapper.findAll('input')).toHaveLength(0);
    wrapper.unmount();
  });

  it('stops a create when validation fails', async () => {
    runtime.api.getDepositAmountOptions.mockResolvedValue([]);
    runtime.validate.mockResolvedValueOnce(false);
    const wrapper = mount(CatalogPage, {
      props: { kind: 'deposit-amount' },
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();

    await button(wrapper, 'page.finance.common.create').trigger('click');
    await button(wrapper, 'page.rbacCommon.save').trigger('click');
    await flushPromises();

    expect(runtime.api.createDepositAmountOption).not.toHaveBeenCalled();
    expect(wrapper.findAll('input')).toHaveLength(2);
    wrapper.unmount();
  });

  it('retains create input after failure, unlocks retry, and closes on success', async () => {
    runtime.api.getDepositAmountOptions.mockResolvedValue([]);
    runtime.api.createDepositAmountOption
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce(undefined);
    const errorHandler = vi.fn();
    const wrapper = mount(CatalogPage, {
      props: { kind: 'deposit-amount' },
      global: {
        config: { errorHandler },
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();
    await button(wrapper, 'page.finance.common.create').trigger('click');
    const inputs = wrapper.findAll('input');
    await inputs[0]?.setValue('5000.00');
    await inputs[1]?.setValue('50.00');

    await button(wrapper, 'page.rbacCommon.save').trigger('click');
    await flushPromises();
    expect(errorHandler).toHaveBeenCalledOnce();
    expect(
      wrapper.findAll('input').map((input) => input.element.value),
    ).toEqual(['5000.00', '50.00']);
    expect(
      button(wrapper, 'page.rbacCommon.save').attributes('disabled'),
    ).toBeUndefined();

    await button(wrapper, 'page.rbacCommon.save').trigger('click');
    await flushPromises();
    expect(runtime.api.createDepositAmountOption).toHaveBeenCalledTimes(2);
    expect(runtime.api.createDepositAmountOption).toHaveBeenLastCalledWith({
      amount: '5000.00',
      gift: '50.00',
    });
    expect(wrapper.findAll('input')).toHaveLength(0);
    wrapper.unmount();
  });

  it('keeps a dirty editor open when discard confirmation is cancelled', async () => {
    const wrapper = mount(CatalogPage, {
      props: { kind: 'withdrawal-bank' },
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();
    await button(wrapper, 'page.rbacCommon.edit').trigger('click');
    await flushPromises();
    const name = wrapper
      .findAll('input')
      .find((input) => input.element.type === 'text');
    if (!name) throw new Error('Bank name input is missing');
    await name.setValue('Changed Bank');
    runtime.confirm.mockRejectedValueOnce(new Error('cancelled'));
    const done = vi.fn();

    await runtime.dialogBeforeClose?.(done);

    expect(runtime.confirm).toHaveBeenCalledOnce();
    expect(done).not.toHaveBeenCalled();
    wrapper.unmount();
  });

  it('closes an unchanged editor without confirmation', async () => {
    const wrapper = mount(CatalogPage, {
      props: { kind: 'withdrawal-bank' },
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();
    await button(wrapper, 'page.rbacCommon.edit').trigger('click');
    const done = vi.fn();

    await runtime.dialogBeforeClose?.(done);

    expect(runtime.confirm).not.toHaveBeenCalled();
    expect(done).toHaveBeenCalledOnce();
    wrapper.unmount();
  });

  it('closes a dirty editor after discard is confirmed', async () => {
    const wrapper = mount(CatalogPage, {
      props: { kind: 'withdrawal-bank' },
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();
    await button(wrapper, 'page.rbacCommon.edit').trigger('click');
    const name = wrapper
      .findAll('input')
      .find((input) => input.element.type === 'text');
    if (!name) throw new Error('Bank name input is missing');
    await name.setValue('Changed Bank');
    const done = vi.fn();

    await runtime.dialogBeforeClose?.(done);

    expect(runtime.confirm).toHaveBeenCalledOnce();
    expect(done).toHaveBeenCalledOnce();
    wrapper.unmount();
  });

  it('does not remove a catalog row when confirmation is cancelled', async () => {
    const wrapper = mount(CatalogPage, {
      props: { kind: 'withdrawal-bank' },
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();
    runtime.confirm.mockRejectedValueOnce(new Error('cancelled'));

    await button(wrapper, 'page.rbacCommon.remove').trigger('click');
    await flushPromises();

    expect(runtime.confirm).toHaveBeenCalledOnce();
    expect(runtime.api.removeWithdrawalBank).not.toHaveBeenCalled();
    wrapper.unmount();
  });
});
