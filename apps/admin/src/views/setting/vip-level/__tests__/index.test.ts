import { flushPromises, mount } from '@vue/test-utils';
import { createMemoryHistory, createRouter, RouterView } from 'vue-router';

import { registerAccessDirective } from '@vben/access';
import { i18n } from '@vben/locales';
import { useAccessStore } from '@vben/stores';

import { ElMessage } from 'element-plus';
import { createPinia } from 'pinia';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import page from '#/locales/langs/en-US/page.json';

import VipLevelSetting from '../index.vue';

const request = vi.hoisted(() => ({ post: vi.fn() }));
vi.mock('#/api/request', () => ({ requestClient: request }));

const rules = Array.from({ length: 10 }, (_, index) => ({
  experienceThreshold: `${index + 1}.00`,
  vipBonusRate: '0.00',
  vipLevel: index + 1,
}));

beforeEach(() => {
  request.post.mockReset().mockResolvedValueOnce({ rules: [] });
  i18n.global.locale.value = 'en-US';
  i18n.global.setLocaleMessage('en-US', { page });
});

afterEach(() => {
  ElMessage.closeAll();
  vi.restoreAllMocks();
});

async function mountSetting(writable = true) {
  const pinia = createPinia();
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ component: VipLevelSetting, path: '/system/vip-level' }],
  });
  useAccessStore(pinia).setAccessCodes(
    writable ? ['setting:vip-level:update'] : [],
  );
  await router.push('/system/vip-level');
  const onError = vi.fn();
  const wrapper = mount(RouterView, {
    global: {
      config: { errorHandler: onError },
      directives: { loading: () => undefined },
      plugins: [pinia, router, registerAccessDirective],
    },
  });
  await flushPromises();
  return { onError, wrapper };
}

it('loads ten fixed levels and saves exact two-place thresholds together', async () => {
  const { wrapper } = await mountSetting();
  const success = vi.spyOn(ElMessage, 'success');
  const button = wrapper.get<HTMLButtonElement>('button[type=submit]');
  expect(button.element.disabled).toBe(true);
  expect(
    wrapper.findAll('th[scope=row]').map((heading) => heading.text()),
  ).toEqual(rules.map(({ vipLevel }) => `VIP${vipLevel}`));
  const high = '9'.repeat(21);
  const values = [
    '0001',
    '2.5',
    '3.25',
    '4',
    '5',
    '6',
    '7',
    '8',
    `${high}.98`,
    `${high}.99`,
  ];
  for (const [index, value] of values.entries()) {
    const input = wrapper.get<HTMLInputElement>(
      `input[aria-label="Cumulative experience required for VIP${index + 1}"]`,
    );
    expect(input.element.value).toBe('');
    await input.setValue(value);
  }
  expect(button.element.disabled).toBe(false);

  request.post.mockResolvedValueOnce(null);
  await wrapper.get('form').trigger('submit');
  await flushPromises();

  expect(request.post.mock.calls).toEqual([
    ['/setting/vip-level'],
    [
      '/setting/vip-level/update',
      {
        rules: [
          '1.00',
          '2.50',
          '3.25',
          '4.00',
          '5.00',
          '6.00',
          '7.00',
          '8.00',
          `${high}.98`,
          `${high}.99`,
        ].map((experienceThreshold, index) => ({
          experienceThreshold,
          vipBonusRate: '0.00',
          vipLevel: index + 1,
        })),
      },
    ],
  ]);
  expect(success).toHaveBeenCalledExactlyOnceWith('VIP level settings saved');
  expect(button.element.disabled).toBe(true);
  wrapper.unmount();
});

it('blocks incomplete, invalid, equal, and descending thresholds before saving', async () => {
  const { wrapper } = await mountSetting();
  const first = wrapper.get(
    'input[aria-label="Cumulative experience required for VIP1"]',
  );
  const second = wrapper.get(
    'input[aria-label="Cumulative experience required for VIP2"]',
  );
  const form = wrapper.get('form');
  await first.setValue('5');

  for (const invalid of ['', '0.00', '-1', '5.001', '5e2', '1'.repeat(22)]) {
    await second.setValue(invalid);
    await form.trigger('submit');
    await vi.waitFor(() =>
      expect(wrapper.text()).toContain(page.vipLevelSetting.invalidThreshold),
    );
    expect(second.attributes('aria-invalid')).toBe('true');
  }
  for (const invalid of ['5.00', '4.99']) {
    await second.setValue(invalid);
    await form.trigger('submit');
    await vi.waitFor(() =>
      expect(wrapper.text()).toContain(page.vipLevelSetting.ascending),
    );
    expect(second.attributes('aria-invalid')).toBe('true');
  }

  expect(request.post).toHaveBeenCalledExactlyOnceWith('/setting/vip-level');
  wrapper.unmount();
});

it('saves equal bonus rates and rejects blank, invalid and decreasing rates', async () => {
  request.post
    .mockReset()
    .mockResolvedValueOnce({ rules: structuredClone(rules) });
  const { wrapper } = await mountSetting();
  const inputs = wrapper.findAll<HTMLInputElement>(
    'input[aria-label*="bonus rate"]',
  );
  expect(inputs).toHaveLength(10);
  const ninth = wrapper.get('input[aria-label="VIP9 bonus rate (%)"]');
  const last = wrapper.get('input[aria-label="VIP10 bonus rate (%)"]');
  const form = wrapper.get('form');
  await ninth.setValue('0.5');
  for (const invalid of ['', '-1', '0.49', '100.01', '0.501']) {
    await last.setValue(invalid);
    await form.trigger('submit');
    expect(last.attributes('aria-invalid')).toBe('true');
  }
  expect(request.post).toHaveBeenCalledTimes(1);
  await last.setValue('0.5');
  await form.trigger('submit');
  await flushPromises();
  expect(request.post).toHaveBeenLastCalledWith('/setting/vip-level/update', {
    rules: rules.map((rule) => ({
      ...rule,
      vipBonusRate: rule.vipLevel >= 9 ? '0.50' : '0.00',
    })),
  });
  wrapper.unmount();
});

it('keeps edits after a failed save and submits them again on retry', async () => {
  request.post
    .mockReset()
    .mockResolvedValueOnce({ rules })
    .mockRejectedValueOnce(new Error('Save failed'))
    .mockResolvedValueOnce(null);
  const { onError, wrapper } = await mountSetting();
  const success = vi.spyOn(ElMessage, 'success');
  const input = wrapper.get<HTMLInputElement>(
    'input[aria-label="Cumulative experience required for VIP1"]',
  );
  expect(input.element.value).toBe('1.00');

  await input.setValue('1.25');
  await wrapper.get('form').trigger('submit');
  await flushPromises();
  expect(onError).toHaveBeenCalledOnce();
  expect(input.element.value).toBe('1.25');
  expect(input.element.disabled).toBe(false);
  expect(success).not.toHaveBeenCalled();

  await wrapper.get('form').trigger('submit');
  await flushPromises();
  expect(request.post.mock.calls[2]).toEqual(request.post.mock.calls[1]);
  expect(success).toHaveBeenCalledOnce();
  wrapper.unmount();
});

it('renders the rule thresholds read-only without the update access code', async () => {
  request.post.mockReset().mockResolvedValueOnce({ rules });
  const { wrapper } = await mountSetting(false);

  expect(wrapper.findAll('input[readonly]')).toHaveLength(20);
  expect(wrapper.find('button[type=submit]').exists()).toBe(false);
  await wrapper.get('form').trigger('submit');
  expect(request.post).toHaveBeenCalledExactlyOnceWith('/setting/vip-level');
  wrapper.unmount();
});
