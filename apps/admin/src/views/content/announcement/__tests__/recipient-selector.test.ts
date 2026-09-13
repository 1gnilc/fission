/* eslint-disable vue/one-component-per-file -- Local stubs keep the recipient workflow test focused. */
import type { ContentApi } from '#/api/content';

import { mount } from '@vue/test-utils';

import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import RecipientSelector from '../components/recipient-selector.vue';

const runtime = vi.hoisted(() => ({
  messages: { error: vi.fn(), warning: vi.fn() },
  search: vi.fn(),
}));

vi.mock('#/api/content', () => ({
  ContentApi: { AnnouncementRecipientLimit: 1000 },
  searchAnnouncementRecipients: runtime.search,
}));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    VbenButton: defineComponent({
      props: {
        ariaLabel: { default: '', type: String },
        disabled: Boolean,
      },
      emits: ['click'],
      setup(props, { emit, slots }) {
        return () =>
          h(
            'button',
            {
              'aria-label': props.ariaLabel,
              disabled: props.disabled,
              onClick: () => emit('click'),
            },
            slots.default?.(),
          );
      },
    }),
  };
});

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    ElCheckbox: defineComponent({
      name: 'ElCheckbox',
      props: { modelValue: Boolean },
      emits: ['change'],
      setup(props, { emit, slots }) {
        return () =>
          h('label', [
            h('input', {
              checked: props.modelValue,
              onChange: () => emit('change', !props.modelValue),
              type: 'checkbox',
            }),
            slots.default?.(),
          ]);
      },
    }),
    ElInput: defineComponent({
      name: 'ElInput',
      props: { modelValue: { default: '', type: String } },
      emits: ['update:modelValue'],
      setup(props, { emit }) {
        return () =>
          h('input', {
            onInput: (event: Event) =>
              emit(
                'update:modelValue',
                (event.target as HTMLInputElement).value,
              ),
            value: props.modelValue,
          });
      },
    }),
    ElMessage: runtime.messages,
    ElPagination: defineComponent({
      name: 'ElPagination',
      emits: ['current-change'],
      render: () => null,
    }),
    ElTag: defineComponent({
      name: 'ElTag',
      props: { closable: Boolean },
      emits: ['close'],
      setup(props, { emit, slots }) {
        return () =>
          h('span', [
            slots.default?.(),
            props.closable
              ? h(
                  'button',
                  {
                    'aria-label': 'el.tag.close',
                    onClick: () => emit('close'),
                    type: 'button',
                  },
                  '×',
                )
              : null,
          ]);
      },
    }),
  };
});

function recipient(id: number): ContentApi.AnnouncementRecipient {
  return {
    dialCode: id % 2 === 0 ? '1' : '234',
    id: String(id),
    phone: `801234${String(id).padStart(4, '0')}`,
  };
}

describe('announcement recipient selector', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.clearAllMocks();
    runtime.search.mockResolvedValue([]);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('does not enumerate Customers and searches only after four digits and 300 ms', async () => {
    const result = recipient(7);
    runtime.search.mockResolvedValueOnce([result]);
    const wrapper = mount(RecipientSelector, {
      global: { directives: { loading: () => undefined } },
      props: { modelValue: [] },
    });

    expect(runtime.search).not.toHaveBeenCalled();
    await wrapper.get('#announcement-recipient-prefix').setValue('801');
    await vi.advanceTimersByTimeAsync(300);
    expect(runtime.search).not.toHaveBeenCalled();

    await wrapper.get('#announcement-recipient-prefix').setValue('8012');
    await vi.advanceTimersByTimeAsync(299);
    expect(runtime.search).not.toHaveBeenCalled();
    await vi.advanceTimersByTimeAsync(1);

    expect(runtime.search).toHaveBeenCalledWith('234', '8012');
    expect(wrapper.text()).toContain('+234 8012340007');
    expect(wrapper.text()).not.toContain('Customer 7');
  });

  it('keeps only the first fifteen digits of the phone prefix', async () => {
    const wrapper = mount(RecipientSelector, {
      global: { directives: { loading: () => undefined } },
      props: { modelValue: [] },
    });

    await wrapper
      .get('#announcement-recipient-prefix')
      .setValue('1234 5678 9012 3456');
    await vi.advanceTimersByTimeAsync(300);

    expect(runtime.search).toHaveBeenCalledWith('234', '123456789012345');
  });

  it('repeats the prefix search after the international dial code changes', async () => {
    const wrapper = mount(RecipientSelector, {
      global: { directives: { loading: () => undefined } },
      props: { modelValue: [] },
    });

    await wrapper.get('#announcement-recipient-prefix').setValue('8012');
    await vi.advanceTimersByTimeAsync(300);
    await wrapper.get('#announcement-recipient-dial-code').setValue('+1');
    await vi.advanceTimersByTimeAsync(300);

    expect(runtime.search.mock.calls).toEqual([
      ['234', '8012'],
      ['1', '8012'],
    ]);
  });

  it('keeps current results when filtering leaves the phone prefix unchanged', async () => {
    runtime.search.mockResolvedValueOnce([recipient(7)]);
    const wrapper = mount(RecipientSelector, {
      global: { directives: { loading: () => undefined } },
      props: { modelValue: [] },
    });

    await wrapper.get('#announcement-recipient-prefix').setValue('8012');
    await vi.advanceTimersByTimeAsync(300);
    expect(wrapper.text()).toContain('+234 8012340007');

    await wrapper.get('#announcement-recipient-prefix').setValue('8012x');
    await vi.advanceTimersByTimeAsync(300);

    expect(runtime.search).toHaveBeenCalledOnce();
    expect(wrapper.text()).toContain('+234 8012340007');
  });

  it('keeps only the newest remote search result when requests finish out of order', async () => {
    let resolveFirst:
      | ((value: ContentApi.AnnouncementRecipient[]) => void)
      | undefined;
    runtime.search
      .mockReturnValueOnce(
        new Promise<ContentApi.AnnouncementRecipient[]>((resolve) => {
          resolveFirst = resolve;
        }),
      )
      .mockResolvedValueOnce([recipient(2)]);
    const wrapper = mount(RecipientSelector, {
      global: { directives: { loading: () => undefined } },
      props: { modelValue: [] },
    });

    await wrapper.get('#announcement-recipient-prefix').setValue('8012');
    await vi.advanceTimersByTimeAsync(300);
    await wrapper.get('#announcement-recipient-prefix').setValue('9012');
    await vi.advanceTimersByTimeAsync(300);
    expect(wrapper.text()).toContain('+1 8012340002');

    resolveFirst?.([recipient(1)]);
    await Promise.resolve();
    await wrapper.vm.$nextTick();

    expect(wrapper.text()).toContain('+1 8012340002');
    expect(wrapper.text()).not.toContain('+234 8012340001');
  });

  it('adds multiple candidates without duplicates and keeps selected recipients separate', async () => {
    const candidates = [recipient(1), recipient(2)];
    const firstCandidate = candidates[0];
    if (!firstCandidate) throw new Error('First candidate is missing');
    runtime.search.mockResolvedValueOnce(candidates);
    const wrapper = mount(RecipientSelector, {
      global: { directives: { loading: () => undefined } },
      props: { modelValue: [] },
    });
    await wrapper.get('#announcement-recipient-prefix').setValue('8012');
    await vi.advanceTimersByTimeAsync(300);

    const checkboxes = wrapper.findAllComponents({ name: 'ElCheckbox' });
    checkboxes[0]?.vm.$emit('change', true);
    await wrapper.vm.$nextTick();
    expect(wrapper.emitted('update:modelValue')?.at(-1)?.[0]).toEqual([
      firstCandidate,
    ]);

    await wrapper.setProps({ modelValue: [firstCandidate] });
    wrapper
      .findAllComponents({ name: 'ElCheckbox' })[1]
      ?.vm.$emit('change', true);
    await wrapper.vm.$nextTick();
    expect(wrapper.emitted('update:modelValue')?.at(-1)?.[0]).toEqual(
      candidates,
    );

    await wrapper.setProps({ modelValue: candidates });
    wrapper
      .findAllComponents({ name: 'ElCheckbox' })[0]
      ?.vm.$emit('change', true);
    await wrapper.vm.$nextTick();
    expect(wrapper.emitted('update:modelValue')?.at(-1)?.[0]).toEqual(
      candidates,
    );
    expect(wrapper.text()).toContain('page.announcement.recipients.selected');
    expect(
      wrapper.find('.announcement-recipient-selector__candidates').exists(),
    ).toBe(true);
    expect(wrapper.findAllComponents({ name: 'ElTag' })).toHaveLength(2);
  });

  it('enforces the 1000-recipient limit before changing the selection', async () => {
    const selected = Array.from({ length: 1000 }, (_, index) =>
      recipient(index),
    );
    runtime.search.mockResolvedValueOnce([recipient(1001)]);
    const wrapper = mount(RecipientSelector, {
      global: { directives: { loading: () => undefined } },
      props: { modelValue: selected },
    });
    await wrapper.get('#announcement-recipient-prefix').setValue('8012');
    await vi.advanceTimersByTimeAsync(300);

    wrapper.findComponent({ name: 'ElCheckbox' }).vm.$emit('change', true);
    await wrapper.vm.$nextTick();

    expect(runtime.messages.warning).toHaveBeenCalledWith(
      'page.announcement.validation.recipientLimit',
    );
    expect(wrapper.emitted('update:modelValue')).toBeUndefined();
  });

  it('paginates selected recipients locally and removes through an accessible action', async () => {
    const selected = Array.from({ length: 21 }, (_, index) =>
      recipient(index + 1),
    );
    const wrapper = mount(RecipientSelector, {
      global: { directives: { loading: () => undefined } },
      props: { modelValue: selected },
    });

    expect(wrapper.text()).toContain('+234 8012340001');
    expect(wrapper.text()).not.toContain('+234 8012340021');
    wrapper
      .findComponent({ name: 'ElPagination' })
      .vm.$emit('current-change', 2);
    await wrapper.vm.$nextTick();
    expect(wrapper.text()).toContain('+234 8012340021');

    await wrapper.get('[aria-label="el.tag.close"]').trigger('click');
    expect(wrapper.emitted('update:modelValue')?.at(-1)?.[0]).toHaveLength(20);
  });
});
