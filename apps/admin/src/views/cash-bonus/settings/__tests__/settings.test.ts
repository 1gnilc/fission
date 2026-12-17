import type { VueWrapper } from '@vue/test-utils';

import type { CashBonusApi } from '#/api';

import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import Settings from '../index.vue';

const runtime = vi.hoisted(() => ({
  estimate: vi.fn(),
  load: vi.fn(),
  save: vi.fn(),
  accessCodes: [] as string[],
}));

vi.mock('#/api', () => ({
  estimateCashBonus: runtime.estimate,
  getCashBonusSettings: runtime.load,
  updateCashBonusSettings: runtime.save,
  CustomerApi: { ReferralTiers: ['REGULAR', 'GOLD', 'PLATINUM', 'DIAMOND'] },
}));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('@vben/access', () => ({
  useAccess: () => ({
    hasAccessByCodes: (codes: string[]) =>
      codes.every((code) => runtime.accessCodes.includes(code)),
  }),
}));
vi.mock('@vben/common-ui', () => ({
  Page: { template: '<main><slot /></main>' },
}));
vi.mock('vue-router', () => ({ onBeforeRouteLeave: vi.fn() }));

const SETTINGS: CashBonusApi.Settings = {
  enabled: false,
  rewardAmount: '1000000.000000',
  requiredVipLevel: 1,
  inviteVipLevel: 1,
  inviteCount: 20,
  requiredReferralTier: 'DIAMOND',
  finalVipLevel: 5,
  finalInviteCount: 5,
};

async function mountSettings() {
  const wrapper = mount(Settings, { attachTo: document.body });
  await flushPromises();
  return wrapper;
}

function field(wrapper: VueWrapper, label: string) {
  const target = wrapper
    .findAll('label')
    .find((element) => element.text() === `cash-bonus.fields.${label}`)
    ?.attributes('for');
  if (!target) throw new Error(`Missing input label for ${label}`);
  return wrapper.get<HTMLInputElement>(`input[id="${target}"]`);
}

function button(wrapper: VueWrapper, label: string) {
  const target = wrapper
    .findAll('button')
    .find((element) => element.text() === label);
  if (!target) throw new Error(`Missing button ${label}`);
  return target;
}

beforeEach(() => {
  vi.resetAllMocks();
  runtime.accessCodes = [
    'cash-bonus:settings:estimate',
    'cash-bonus:settings:update',
  ];
  runtime.load.mockResolvedValue(SETTINGS);
  runtime.save.mockResolvedValue(undefined);
  runtime.estimate.mockResolvedValue({
    eligibleCustomerCount: 2,
    estimatedAmount: '24691357802469134.24',
  });
});

describe('cash bonus settings', () => {
  it('estimates the draft without saving, rejects invalid targets and clears a failed estimate', async () => {
    runtime.accessCodes = ['cash-bonus:settings:estimate'];
    const wrapper = await mountSettings();
    const amount = field(wrapper, 'rewardAmount');
    const finalInviteCount = field(wrapper, 'finalInviteCount');
    expect(wrapper.text()).not.toContain('cash-bonus.settings.save');
    await amount.setValue('12345678901234567.12');
    await finalInviteCount.setValue('0');
    await button(wrapper, 'cash-bonus.estimate.run').trigger('click');
    expect(runtime.estimate).not.toHaveBeenCalled();
    await vi.waitFor(() =>
      expect(wrapper.text()).toContain('cash-bonus.validation.count'),
    );

    await finalInviteCount.setValue('21');
    await button(wrapper, 'cash-bonus.estimate.run').trigger('click');
    await flushPromises();
    expect(runtime.estimate).toHaveBeenCalledExactlyOnceWith({
      ...SETTINGS,
      finalInviteCount: 21,
      rewardAmount: '12345678901234567.12',
    });
    expect(runtime.save).not.toHaveBeenCalled();
    expect(wrapper.text()).toContain('₦24,691,357,802,469,134.24');

    runtime.estimate.mockRejectedValueOnce(new Error('network unavailable'));
    await button(wrapper, 'cash-bonus.estimate.recalculate').trigger('click');
    await flushPromises();
    expect(wrapper.text()).toContain('cash-bonus.estimate.failed');
    expect(wrapper.text()).not.toContain('₦24,691,357,802,469,134.24');
    expect(amount.element.value).toBe('12345678901234567.12');
    wrapper.unmount();
  });

  it('estimates and saves a larger task three target at a lower VIP level', async () => {
    const rules = { ...SETTINGS, inviteVipLevel: 5, finalVipLevel: 1 };
    runtime.load.mockResolvedValueOnce(rules);
    const wrapper = await mountSettings();
    await field(wrapper, 'finalInviteCount').setValue('21');
    const expected = {
      ...rules,
      rewardAmount: '1000000.00',
      finalInviteCount: 21,
    };
    await button(wrapper, 'cash-bonus.estimate.run').trigger('click');
    await flushPromises();
    expect(runtime.estimate).toHaveBeenCalledExactlyOnceWith(expected);
    await wrapper.get('form').trigger('submit');
    await flushPromises();
    await button(wrapper, 'cash-bonus.settings.confirmSave').trigger('click');
    expect(runtime.save).toHaveBeenCalledExactlyOnceWith(expected);
    wrapper.unmount();
  });

  it('shows only changed values and retains the draft for retry when saving fails', async () => {
    const wrapper = await mountSettings();
    const amount = field(wrapper, 'rewardAmount');
    await amount.setValue('1200000.1');
    await wrapper.get('form').trigger('submit');
    await flushPromises();
    const dialog = wrapper.get('[role="dialog"]');
    const rows = dialog.findAll('tbody tr');
    expect(rows).toHaveLength(1);
    expect(rows[0]?.findAll('td').map((cell) => cell.text())).toEqual([
      '₦1,000,000.00',
      '₦1,200,000.10',
    ]);
    expect(runtime.save).not.toHaveBeenCalled();

    runtime.save.mockRejectedValueOnce(new Error('request failed'));
    await button(wrapper, 'cash-bonus.settings.confirmSave').trigger('click');
    await flushPromises();
    expect(wrapper.get('[role="dialog"]').isVisible()).toBe(true);
    expect(dialog.text()).toContain('cash-bonus.settings.saveFailed');
    expect(amount.element.value).toBe('1200000.1');

    await button(wrapper, 'cash-bonus.settings.confirmSave').trigger('click');
    await flushPromises();
    expect(runtime.save.mock.calls).toEqual([
      [{ ...SETTINGS, rewardAmount: '1200000.10' }],
      [{ ...SETTINGS, rewardAmount: '1200000.10' }],
    ]);
    expect(amount.element.value).toBe('1200000.10');
    expect(
      button(wrapper, 'cash-bonus.settings.save').attributes('disabled'),
    ).toBeDefined();
    wrapper.unmount();
  });
});
