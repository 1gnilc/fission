import type { PageResult } from '#/api/core/customer';

import { enableAutoUnmount, flushPromises, mount } from '@vue/test-utils';
import { createMemoryHistory, createRouter } from 'vue-router';

import { getCurrentTimezone, setCurrentTimezone } from '@vben/utils';

import { createPinia, setActivePinia } from 'pinia';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { getTeamOverview } from '#/api/core';
import {
  getLotteryActivity,
  getLotteryEntries,
  getLotteryPublished,
  LotteryApi,
} from '#/api/core/lottery';
import { usePreferences } from '#/stores';
import LotteryDetail from '#/views/lottery/detail.vue';
import LotteryEntries from '#/views/lottery/entries.vue';
import LotteryHome from '#/views/lottery/index.vue';
import LotteryInvite from '#/views/lottery/invite.vue';
import LotteryRewards from '#/views/lottery/rewards.vue';

import { RouteStub } from './support/route-stub';
import { setupTestI18n } from './support/setup-i18n';

vi.mock('#/api/core/lottery', async (importOriginal) => {
  const actual = await importOriginal<typeof import('#/api/core/lottery')>();
  return {
    ...actual,
    getLotteryEntries: vi.fn(),
    getLotteryActivity: vi.fn(),
    getLotteryPublished: vi.fn(),
  };
});
vi.mock('#/api/core', () => ({ getTeamOverview: vi.fn() }));
vi.mock('qrcode', () => ({
  default: {
    toDataURL: vi
      .fn()
      .mockResolvedValue(
        'data:image/svg+xml,<svg xmlns="http://www.w3.org/2000/svg"/>',
      ),
  },
}));

const teamOverview = {
  invitationCode: '001234',
  directRegistrationCount: '25',
  everDepositedCustomerCount: '17',
  level1CommissionRate: '10.00',
  level1Count: '25',
  level1TotalEarned: '0.00',
  level2CommissionRate: '2.00',
  level2Count: '0',
  level2TotalEarned: '0.00',
  level3CommissionRate: '1.00',
  level3Count: '0',
  level3TotalEarned: '0.00',
  qualifiedDirectReferralCount: '17',
  todayTeamSize: '1',
  todayNewEverDepositedCustomerCount: '1',
  totalTeamSize: '25',
};

enableAutoUnmount(afterEach);
beforeEach(() => {
  vi.clearAllMocks();
});

function response<T>(list: T[], totalCount = list.length): PageResult<T> {
  return {
    list,
    totalCount,
    currentPage: 1,
    pageSize: 20,
    totalPage: Math.ceil(totalCount / 20),
  };
}
function entry(number: string): LotteryApi.Entry {
  return {
    number,
    roundId: '91',
    roundCode: '2026-08',
    createTime: '2026-09-01T10:00:00Z',
    drawTime: '2026-09-15T10:00:00Z',
    timeZone: 'Africa/Lagos',
    progressStatus: 'SETTLED',
    tier: 1,
    amount: '1234567890123456.75',
  };
}
async function globals() {
  const pinia = createPinia();
  setActivePinia(pinia);
  usePreferences().setLocale('en-US');
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: RouteStub, name: 'home' },
      { path: '/register', component: RouteStub, name: 'register' },
      { path: '/lottery', component: RouteStub, name: 'lottery' },
      {
        path: '/lottery/history',
        component: RouteStub,
        name: 'lottery-history',
      },
      {
        path: '/lottery/rewards',
        component: RouteStub,
        name: 'lottery-rewards',
      },
      { path: '/lottery/invite', component: RouteStub, name: 'lottery-invite' },
      {
        path: '/lottery/entries/:roundId/:number',
        component: RouteStub,
        name: 'lottery-entry',
      },
    ],
  });
  await router.push('/lottery');
  await router.isReady();
  const i18n = await setupTestI18n();
  return { plugins: [pinia, router, i18n], stubs: { NavBar: true } };
}

describe('lottery customer views', () => {
  it('displays the configured Nigerian midnight instead of the browser’s 07:00', async () => {
    const previousTimeZone = getCurrentTimezone();
    setCurrentTimezone('Asia/Shanghai');
    const activity = {
      id: '91',
      code: '2026-09',
      timeZone: 'Africa/Lagos',
      startTime: '2026-09-26T23:00:00Z',
      drawTime: '2026-09-27T23:00:00Z',
      entryCount: '125',
      progressStatus: LotteryApi.ProgressStatuses[1],
      prizes: LotteryApi.PrizeTiers.map((tier) => ({
        tier,
        slotCount: 1,
        amount: '100.00',
      })),
    };
    vi.mocked(getLotteryActivity).mockResolvedValue(activity);
    vi.mocked(getLotteryPublished).mockResolvedValue(null);
    vi.mocked(getLotteryEntries).mockResolvedValue(response([]));
    try {
      const wrapper = mount(LotteryHome, { global: await globals() });
      await flushPromises();
      expect(wrapper.get('.lottery-page__facts time').text()).toBe(
        '28 Sep · 00:00',
      );
      expect(wrapper.get('.lottery-page__facts small').text()).toBe(
        'GMT+01:00',
      );
      expect(getCurrentTimezone()).toBe('Asia/Shanghai');
    } finally {
      setCurrentTimezone(previousTimeZone);
    }
  });

  it.each([
    {
      timeZone: 'Africa/Lagos',
      short: '28 Sep · 00:00',
      start: '2026-09-27 00:00:00',
      draw: '2026-09-28 00:00:00',
    },
    {
      timeZone: 'America/New_York',
      short: '27 Sep · 19:00',
      start: '2026-09-26 19:00:00',
      draw: '2026-09-27 19:00:00',
    },
  ])(
    'uses the response time zone $timeZone throughout Lottery views',
    async ({ timeZone, short, start, draw }) => {
      const previousTimeZone = getCurrentTimezone();
      setCurrentTimezone('Asia/Shanghai');
      const activity: LotteryApi.Activity = {
        id: '91',
        code: '2026-09',
        timeZone,
        startTime: '2026-09-26T23:00:00Z',
        drawTime: '2026-09-27T23:00:00Z',
        progressStatus: 'NOT_STARTED',
        entryCount: '125',
        prizes: LotteryApi.PrizeTiers.map((tier) => ({
          tier,
          slotCount: 1,
          amount: '100.00',
        })),
      };
      vi.mocked(getLotteryActivity).mockResolvedValue(activity);
      vi.mocked(getLotteryPublished).mockResolvedValue({
        id: '90',
        code: '2026-08',
        timeZone,
        drawTime: activity.startTime,
        winners: [],
      });
      vi.mocked(getLotteryEntries).mockResolvedValue(response([]));
      vi.mocked(getTeamOverview).mockResolvedValue(teamOverview);
      try {
        const home = mount(LotteryHome, { global: await globals() });
        await flushPromises();
        expect(home.get('.lottery-page__facts time').text()).toBe(short);
        expect(home.get('.lottery-page__facts time').attributes('title')).toBe(
          draw,
        );
        expect(home.get('.lottery-screen__notice').text()).toContain(start);
        expect(home.get('.lottery-page__result-round time').text()).toBe(start);
        home.unmount();

        const rewards = mount(LotteryRewards, { global: await globals() });
        await flushPromises();
        expect(
          rewards
            .findAll('.lottery-rewards__schedule dd')
            .map((item) => item.text()),
        ).toEqual([start, draw]);
        rewards.unmount();

        const invite = mount(LotteryInvite, { global: await globals() });
        await flushPromises();
        expect(invite.get('.lottery-screen__notice').text()).toContain(start);
        invite.unmount();

        vi.mocked(getLotteryEntries).mockResolvedValue(
          response([
            {
              ...entry('301'),
              roundId: '90',
              timeZone,
              drawTime: activity.startTime,
            },
          ]),
        );
        const records = mount(LotteryEntries, {
          props: { records: true },
          global: await globals(),
        });
        await flushPromises();
        expect(records.get('.lottery-entries__meta time').text()).toBe(start);
        records.unmount();

        vi.mocked(getLotteryActivity).mockResolvedValue(null);
        const detail = mount(LotteryDetail, {
          props: { roundId: '90', number: '301' },
          global: await globals(),
        });
        await flushPromises();
        expect(detail.findAll('dd').map((item) => item.text())).toContain(
          start,
        );
        detail.unmount();
        expect(getCurrentTimezone()).toBe('Asia/Shanghai');
      } finally {
        setCurrentTimezone(previousTimeZone);
      }
    },
  );

  it('replaces the query when the result filter changes and ignores the older response', async () => {
    let completeOldPage: (value: PageResult<LotteryApi.Entry>) => void = () => {
      throw new Error('The pending request has not been created');
    };
    const oldPage = new Promise<PageResult<LotteryApi.Entry>>((resolve) => {
      completeOldPage = resolve;
    });
    vi.mocked(getLotteryEntries)
      .mockReturnValueOnce(oldPage)
      .mockResolvedValueOnce(response([entry('202')]));
    const wrapper = mount(LotteryEntries, {
      props: { records: true, filter: 'ALL' },
      global: await globals(),
    });
    await flushPromises();
    await wrapper.setProps({ filter: 'WON' });
    await flushPromises();
    expect(getLotteryEntries).toHaveBeenLastCalledWith(
      expect.objectContaining({ currentPage: 1, result: 'WON' }),
    );
    expect(wrapper.get('.lottery-entries__number').text()).toBe('202');
    completeOldPage(response([entry('101')]));
    await flushPromises();
    expect(
      wrapper.findAll('.lottery-entries__number').map((item) => item.text()),
    ).toEqual(['202']);
  });

  it('loads a number within its round and preserves the awarded amount in the result', async () => {
    const number = '0A1B2C';
    vi.mocked(getLotteryEntries).mockResolvedValue(response([entry(number)]));
    const wrapper = mount(LotteryDetail, {
      props: { roundId: '91', number },
      global: await globals(),
    });
    await flushPromises();
    expect(getLotteryEntries).toHaveBeenCalledWith({
      currentPage: 1,
      pageSize: 1,
      roundId: '91',
      number,
    });
    expect(wrapper.get('.lottery-detail__number strong').text()).toBe(number);
    expect(wrapper.get('.lottery-detail__amount').text()).toBe(
      '₦1,234,567,890,123,456.75',
    );
    expect(wrapper.text()).toContain('Added to your balance');
    await wrapper.setProps({ roundId: '92' });
    await flushPromises();
    expect(getLotteryEntries).toHaveBeenLastCalledWith({
      currentPage: 1,
      pageSize: 1,
      roundId: '92',
      number,
    });
    expect(
      wrapper.findAll('button').some((button) => /claim/i.test(button.text())),
    ).toBe(false);
  });

  it('uses this round’s issued numbers for invitation progress rather than lifetime team totals', async () => {
    vi.mocked(getLotteryActivity).mockResolvedValue({
      id: '91',
      code: '2026-09',
      startTime: '2026-01-01T00:00:00Z',
      drawTime: '2030-01-01T00:00:00Z',
      timeZone: 'Africa/Lagos',
      entryCount: '125',
      progressStatus: 'IN_PROGRESS',
      prizes: LotteryApi.PrizeTiers.map((tier) => ({
        tier,
        slotCount: 1,
        amount: '100.50',
      })),
    });
    vi.mocked(getTeamOverview).mockResolvedValue(teamOverview);
    vi.mocked(getLotteryEntries).mockResolvedValue(response([entry('301')], 3));
    const wrapper = mount(LotteryInvite, { global: await globals() });
    await flushPromises();
    expect(getLotteryEntries).toHaveBeenCalledWith({
      currentPage: 1,
      pageSize: 1,
      roundId: '91',
    });
    expect(
      wrapper
        .findAll('.lottery-invite__progress strong')
        .map((item) => item.text()),
    ).toEqual(['3', '3']);
    expect(wrapper.get('.lottery-invite__code strong').text()).toBe('001234');
    expect(wrapper.get('input').element.value).toContain(
      '/register?inviteCode=001234',
    );
  });
});
