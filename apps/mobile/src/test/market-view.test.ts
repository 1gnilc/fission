import type {
  Product,
  ProductCustomerSummary,
  ProductPurchaseResult,
  VipLevelProgress,
} from '#/api/core';
import type { AppLocale } from '#/locales';

import { enableAutoUnmount, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { closeToast } from 'vant/es';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import {
  completeWork,
  getCustomerUserInfo,
  getProductList,
  getProductSummaryList,
  getVipLevelProgress,
  getWorkConfig,
  purchaseProduct,
  transferProductEarnings,
} from '#/api/core';
import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences } from '#/stores';
import MarketView from '#/views/market/index.vue';

vi.mock('#/api/core', () => ({
  completeWork: vi.fn(),
  getCustomerUserInfo: vi.fn(),
  getProductList: vi.fn(),
  getProductSummaryList: vi.fn(),
  getVipLevelProgress: vi.fn(),
  getWorkConfig: vi.fn(),
  purchaseProduct: vi.fn(),
  transferProductEarnings: vi.fn(),
}));

const mocks = {
  completeWork: vi.mocked(completeWork),
  getCustomerUserInfo: vi.mocked(getCustomerUserInfo),
  getProductList: vi.mocked(getProductList),
  getProductSummaryList: vi.mocked(getProductSummaryList),
  getVipLevelProgress: vi.mocked(getVipLevelProgress),
  getWorkConfig: vi.mocked(getWorkConfig),
  purchaseProduct: vi.mocked(purchaseProduct),
  transferProductEarnings: vi.mocked(transferProductEarnings),
};

enableAutoUnmount(afterEach);
afterEach(() => closeToast(true));

describe('market view', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.getCustomerUserInfo.mockResolvedValue(CUSTOMER);
    mocks.getProductList.mockResolvedValue(PRODUCTS);
    mocks.getProductSummaryList.mockResolvedValue(SUMMARIES);
    mocks.getVipLevelProgress.mockResolvedValue(VIP_PROGRESS);
    mocks.getWorkConfig.mockResolvedValue({
      allowedWeekdays: [
        'MONDAY',
        'TUESDAY',
        'WEDNESDAY',
        'THURSDAY',
        'FRIDAY',
        'SATURDAY',
      ],
      workAllowed: true,
    });
    mocks.purchaseProduct.mockResolvedValue(purchaseResult());
    mocks.completeWork.mockResolvedValue({
      completedOrderCount: 2,
      totalEarnings: '60.00',
    });
    mocks.transferProductEarnings.mockResolvedValue(null);
  });

  it('loads a flat Product list with Customer aggregate summaries', async () => {
    const { wrapper } = await mountView(true);

    await vi.waitFor(() => {
      expect(wrapper.findAll('.market-page__plan')).toHaveLength(2);
    });
    expect(wrapper.text()).not.toContain('Solar Products');
    expect(wrapper.findAll('.market-page__product-art img')).toHaveLength(2);
    expect(wrapper.findAll('.market-page__product-title')[0]?.text()).toBe(
      'Solar One',
    );
    expect(wrapper.findAll('.market-page__stat')[0]?.text()).toContain(
      '₦120.00',
    );
    expect(wrapper.findAll('.market-page__stat')[1]?.text()).toContain(
      '₦10.00',
    );
    expect(wrapper.findAll('.market-page__stat')[2]?.text()).toContain(
      '₦200.00',
    );
    expect(mocks.getProductList).toHaveBeenCalledOnce();
    expect(mocks.getProductSummaryList).toHaveBeenCalledOnce();
    expect(mocks.getWorkConfig).toHaveBeenCalledOnce();
    expect(mocks.getVipLevelProgress).toHaveBeenCalledOnce();
    expect(wrapper.text()).toContain(
      'Work days: Monday, Tuesday, Wednesday, Thursday, Friday, Saturday',
    );
  });

  it.each([
    {
      scenario: 'at the limit',
      active: 3,
      disabled: false,
      workAllowed: true,
      workDone: false,
      actions: [['Start work', false]],
      quota: '3 active orders · Purchase limit reached',
    },
    {
      scenario: 'above a reduced limit',
      active: 4,
      disabled: false,
      workAllowed: true,
      workDone: false,
      actions: [['Start work', false]],
      quota: '4 active orders · Purchase limit reached',
    },
    {
      scenario: 'on a non-work day',
      active: 2,
      disabled: false,
      workAllowed: false,
      workDone: false,
      actions: [
        ['Work is unavailable today', true],
        ['Purchase now', false],
      ],
      quota: '2 active orders · 1 more available',
    },
    {
      scenario: 'after all work is complete',
      active: 2,
      disabled: false,
      workAllowed: true,
      workDone: true,
      actions: [
        ["Today's work complete", true],
        ['Purchase now', false],
      ],
      quota: '2 active orders · 1 more available',
    },
    {
      scenario: 'when a disabled product still has active orders',
      active: 2,
      disabled: true,
      workAllowed: true,
      workDone: false,
      actions: [['Start work', false]],
      quota: '2 active orders',
    },
    {
      scenario: 'when a disabled product has no active orders',
      active: 0,
      disabled: true,
      workAllowed: true,
      workDone: false,
      actions: [['Unavailable', true]],
      quota: '',
    },
  ])(
    'renders independent work and purchase actions $scenario',
    async ({ actions, active, disabled, quota, workAllowed, workDone }) => {
      mocks.getProductList.mockResolvedValueOnce([
        { ...SOLAR_ONE, status: disabled ? 'DISABLED' : 'ENABLED' },
      ]);
      mocks.getProductSummaryList.mockResolvedValueOnce([
        {
          ...ACTIVE_SUMMARY,
          activeOrderCount: active,
          workCompletedToday: workDone,
        },
      ]);
      mocks.getWorkConfig.mockResolvedValueOnce({
        allowedWeekdays: ['MONDAY'],
        workAllowed,
      });
      const { wrapper } = await mountView(true);

      await vi.waitFor(() => {
        expect(
          wrapper
            .findAll('button.market-page__action')
            .map((button) => [
              button.text(),
              button.attributes('disabled') !== undefined,
            ]),
        ).toEqual(actions);
      });
      expect(wrapper.findAll('.market-page__quota')[0]?.text() ?? '').toBe(
        quota,
      );
    },
  );

  it('completes work by product and makes a new purchase eligible to work the same day', async () => {
    mocks.getProductSummaryList
      .mockResolvedValueOnce(SUMMARIES)
      .mockResolvedValueOnce([{ ...ACTIVE_SUMMARY, workCompletedToday: true }])
      .mockResolvedValueOnce([{ ...ACTIVE_SUMMARY, activeOrderCount: 3 }]);
    mocks.getVipLevelProgress
      .mockResolvedValueOnce(VIP_PROGRESS)
      .mockResolvedValueOnce({ ...VIP_PROGRESS, vipExperience: '9000.50' });
    const { wrapper } = await mountView(true);

    await vi.waitFor(() => {
      expect(wrapper.findAll('.market-page__plan')).toHaveLength(2);
    });

    const card = wrapper.get('.market-page__plan');
    await card.get('button.market-page__action').trigger('click');
    await vi.waitFor(() => {
      expect(mocks.completeWork).toHaveBeenCalledWith('product-1');
      expect(card.get('button.market-page__action').text()).toBe(
        "Today's work complete",
      );
      expect(
        document.body.querySelector('.van-toast__text')?.textContent,
      ).toContain('2 orders earned ₦60.00');
    });

    const purchase = card
      .findAll('button.market-page__action')
      .find((action) => action.text() === 'Purchase now');
    expect(purchase).toBeDefined();
    await purchase?.trigger('click');
    expect(wrapper.get('.market-page__verification-dialog').text()).toContain(
      'Confirm purchase',
    );
    const review = wrapper.get('.market-page__purchase-review');
    expect(review.text()).toContain('Solar One');
    expect(review.text()).toContain('₦3,000.00');
    expect(review.text()).toContain('+3,000');

    const keyboard = wrapper.getComponent({ name: 'VanNumberKeyboard' });
    keyboard.vm.$emit('update:modelValue', '12345');
    await wrapper.vm.$nextTick();
    expect(mocks.purchaseProduct).not.toHaveBeenCalled();
    keyboard.vm.$emit('update:modelValue', '123456');

    await vi.waitFor(() => {
      expect(mocks.purchaseProduct).toHaveBeenCalledExactlyOnceWith({
        paymentPassword: '123456',
        productId: 'product-1',
      });
      expect(
        card
          .findAll('button.market-page__action')
          .map((action) => action.text()),
      ).toEqual(['Start work']);
      expect(wrapper.get('.vip-level-entry').text()).toContain(
        '9,000.5 total XP',
      );
      expect(document.body.querySelector('.van-toast__text')?.textContent).toBe(
        'Purchase successful. You earned 3,000 XP.',
      );
    });
    expect(wrapper.find('.vip-upgrade-dialog').exists()).toBe(false);
  });

  it('shows the actual old and new levels when one purchase crosses multiple thresholds', async () => {
    mocks.purchaseProduct.mockResolvedValueOnce(
      purchaseResult({
        amount: '12000.50',
        earnedExperience: '12000.50',
        previousVipLevel: 0,
        vipExperience: '12000.50',
        vipLevel: 3,
      }),
    );
    const { router, wrapper } = await mountView(true);

    await vi.waitFor(() => {
      expect(wrapper.findAll('.market-page__plan')).toHaveLength(2);
    });
    const secondProduct = wrapper
      .findAll('.market-page__plan')
      .find((card) => card.text().includes('Solar Two'));
    expect(secondProduct).toBeDefined();
    await secondProduct?.get('button.market-page__action').trigger('click');
    wrapper
      .getComponent({ name: 'VanNumberKeyboard' })
      .vm.$emit('update:modelValue', '123456');

    await vi.waitFor(() => {
      const celebration = wrapper.get('.vip-upgrade-dialog');
      expect(celebration.get('h2').text()).toBe(
        "Congratulations! You've reached VIP3",
      );
      expect(celebration.text()).toContain('You earned 12,000.5 XP');
      expect(celebration.text()).toContain('Standard member → VIP3');
      expect(celebration.text()).toContain('12,000.5 total XP');
    });
    await wrapper.get('.vip-upgrade-dialog .van-button').trigger('click');
    await vi.waitFor(() =>
      expect(router.currentRoute.value.name).toBe('vip-level'),
    );
  });

  it('uses the Chinese order count and exact settlement total returned by work', async () => {
    mocks.completeWork.mockResolvedValueOnce({
      completedOrderCount: 1,
      totalEarnings: '30.25',
    });
    const { wrapper } = await mountView(true, 'zh-CN');

    await vi.waitFor(() =>
      expect(wrapper.findAll('.market-page__plan')).toHaveLength(2),
    );
    await wrapper.get('button.market-page__action').trigger('click');
    await vi.waitFor(() => {
      expect(document.body.querySelector('.van-toast__text')?.textContent).toBe(
        '今日工作已完成\n1 笔订单，共获得 ₦30.25 收益',
      );
    });
  });

  it('offers a read-only retry when a successful purchase cannot refresh its order summaries', async () => {
    mocks.getProductSummaryList
      .mockResolvedValueOnce(SUMMARIES)
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce([{ ...ACTIVE_SUMMARY, activeOrderCount: 3 }]);
    const { wrapper } = await mountView(true);

    await vi.waitFor(() =>
      expect(wrapper.findAll('.market-page__plan')).toHaveLength(2),
    );
    const purchase = wrapper
      .get('.market-page__plan')
      .findAll('button.market-page__action')
      .find((action) => action.text() === 'Purchase now');
    expect(purchase).toBeDefined();
    await purchase?.trigger('click');
    wrapper
      .getComponent({ name: 'VanNumberKeyboard' })
      .vm.$emit('update:modelValue', '123456');

    await vi.waitFor(() => {
      expect(wrapper.text()).toContain('Unable to load products');
      expect(wrapper.find('.market-page__verification-dialog').exists()).toBe(
        false,
      );
    });
    await wrapper.get('.market-page__state button').trigger('click');
    await vi.waitFor(() =>
      expect(wrapper.get('.market-page__plan').text()).toContain(
        'Purchase limit reached',
      ),
    );
    expect(mocks.purchaseProduct).toHaveBeenCalledOnce();
  });

  it('shows guest purchase information without loading private progress or order summaries', async () => {
    const { router, wrapper } = await mountView(false);
    await vi.waitFor(() =>
      expect(wrapper.findAll('.market-page__plan')).toHaveLength(2),
    );

    expect(wrapper.get('.vip-level-entry').text()).toBe(
      'Sign in to see your VIP level',
    );
    expect(wrapper.get('.vip-level-entry').attributes('href')).toBe(
      '/vip-level',
    );
    const card = wrapper.get('.market-page__plan');
    expect(card.text()).toContain('Limit of 3 per customer');
    expect(card.text()).toContain('Earn 3,000 XP with purchase');
    expect(
      card.findAll('button.market-page__action').map((action) => action.text()),
    ).toEqual(['Purchase now']);
    expect(mocks.getVipLevelProgress).not.toHaveBeenCalled();
    expect(mocks.getProductSummaryList).not.toHaveBeenCalled();
    expect(mocks.getCustomerUserInfo).not.toHaveBeenCalled();

    await card.get('button.market-page__action').trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value).toMatchObject({
        name: 'login',
        query: { redirect: '%2Fmarket' },
      });
    });
  });

  it('directs a returning customer without a payment password to setup before checkout', async () => {
    mocks.getProductSummaryList.mockResolvedValueOnce([]);
    mocks.getCustomerUserInfo.mockResolvedValueOnce({
      ...CUSTOMER,
      paymentPasswordSet: false,
    });
    const { router, wrapper } = await mountView(true);
    await vi.waitFor(() =>
      expect(wrapper.findAll('.market-page__plan')).toHaveLength(2),
    );
    await wrapper.get('button.market-page__action').trigger('click');

    await vi.waitFor(() =>
      expect(router.currentRoute.value.name).toBe('security-payment-password'),
    );
    expect(wrapper.find('.market-page__verification-dialog').exists()).toBe(
      false,
    );
    expect(mocks.purchaseProduct).not.toHaveBeenCalled();
  });

  it('transfers a partial earning amount from the selected order', async () => {
    const { wrapper } = await mountView(true);

    await vi.waitFor(() => {
      expect(wrapper.findAll('.market-page__plan')).toHaveLength(2);
    });
    await wrapper.findAll('.market-page__utility')[1]?.trigger('click');
    await wrapper.get('.market-page__amount-input').setValue('30.00');
    await wrapper
      .findAll('.market-page__sheet-actions button')[1]
      ?.trigger('click');
    wrapper
      .getComponent({ name: 'VanNumberKeyboard' })
      .vm.$emit('update:modelValue', '654321');

    await vi.waitFor(() => {
      expect(mocks.transferProductEarnings).toHaveBeenCalledWith(
        'order-1',
        '30.00',
        '654321',
      );
    });
  });

  it('shows empty and failed states from the Product API', async () => {
    mocks.getProductList.mockResolvedValueOnce([]);
    const empty = await mountView(false);
    await vi.waitFor(() => {
      expect(empty.wrapper.text()).toContain('No products are available');
    });
    empty.wrapper.unmount();

    mocks.getProductList.mockRejectedValueOnce(new Error('network'));
    const failed = await mountView(false);
    await vi.waitFor(() => {
      expect(failed.wrapper.text()).toContain('Unable to load products');
    });
  });

  it('uses Product order and ledger routes', async () => {
    const { router, wrapper } = await mountView(true);
    await vi.waitFor(() => {
      expect(wrapper.findAll('.market-page__plan')).toHaveLength(2);
    });

    await wrapper.get('.market-page__orders-button').trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value.name).toBe('market-product-orders');
    });

    await router.push('/market');
    await wrapper.findAll('.market-page__utility')[0]?.trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value).toMatchObject({
        name: 'market-product-ledger',
        query: { productId: 'product-1' },
      });
    });
  });

  async function mountView(
    authenticated: boolean,
    locale: AppLocale = 'en-US',
  ) {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale(locale);
    const auth = useAuthStore();
    if (authenticated) auth.setAccessToken('access');
    const i18n = await setupI18n(createApp(MarketView));
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: MarketView, name: 'market', path: '/market' },
        {
          component: { template: '<main />' },
          name: 'market-product-orders',
          path: '/market/product-orders',
        },
        {
          component: { template: '<main />' },
          name: 'market-product-ledger',
          path: '/market/product-ledger',
        },
        { component: { template: '<main />' }, name: 'login', path: '/login' },
        {
          component: { template: '<main />' },
          name: 'security-payment-password',
          path: '/security/payment-password',
        },
        {
          component: { template: '<main />' },
          name: 'vip-level',
          path: '/vip-level',
        },
      ],
    });
    await router.push('/market');
    await router.isReady();
    const wrapper = mount(MarketView, {
      global: {
        plugins: [pinia, i18n, router],
        stubs: {
          NavBar: {
            template: '<header><slot name="right"></slot></header>',
          },
          VanDialog: {
            props: ['show'],
            template:
              '<section v-if="show"><slot name="title" /><slot /></section>',
          },
          VanNumberKeyboard: {
            emits: ['update:modelValue'],
            name: 'VanNumberKeyboard',
            template: '<div />',
          },
          VanPasswordInput: { template: '<div />' },
          VanPopup: {
            props: ['show'],
            template: '<section v-if="show"><slot /></section>',
          },
        },
      },
    });
    return { router, wrapper };
  }
});

const SOLAR_ONE: Product = {
  amount: '3000.00',
  categoryCode: 'SOLAR',
  categoryId: 'category-1',
  categoryName: 'Solar Products',
  id: 'product-1',
  image: 'images/solar-one.png',
  imageUrl: 'https://example.test/solar-one.png',
  maxActiveOrders: 3,
  name: 'Solar One',
  periodDays: 30,
  priority: 2,
  status: 'ENABLED',
};

const PRODUCTS: Product[] = [
  SOLAR_ONE,
  {
    amount: '12000.50',
    categoryCode: 'SOLAR',
    categoryId: 'category-1',
    categoryName: 'Solar Products',
    id: 'product-2',
    image: 'images/solar-two.png',
    imageUrl: 'https://example.test/solar-two.png',
    maxActiveOrders: 1,
    name: 'Solar Two',
    periodDays: 60,
    priority: 1,
    status: 'ENABLED',
  },
];

const CUSTOMER = {
  dialCode: '234',
  nickname: 'Customer',
  paymentPasswordSet: true,
  phone: '8012345678',
};

const ACTIVE_SUMMARY: ProductCustomerSummary = {
  activeOrderCount: 2,
  earnedAmount: '200.00',
  earningBalance: '120.00',
  productId: 'product-1',
  withdrawableOrders: [
    {
      earningBalance: '120.00',
      orderId: 'order-1',
      orderNo: 'MKT-001',
    },
  ],
  workCompletedToday: false,
  yesterdayEarnings: '10.00',
};
const SUMMARIES = [ACTIVE_SUMMARY];

const VIP_PROGRESS: VipLevelProgress = {
  rules: [],
  vipExperience: '6000.50',
  vipLevel: 0,
};

function purchaseResult(
  overrides: Partial<ProductPurchaseResult> = {},
): ProductPurchaseResult {
  return {
    amount: '3000.00',
    completedDays: 0,
    createTime: '2026-08-14T00:00:00Z',
    earnedAmount: '0.00',
    earnedExperience: '3000.00',
    earningBalance: '0.00',
    endTime: '2026-09-13T00:00:00Z',
    id: 'order-2',
    lastEarning: '0.00',
    lastEarningDate: null,
    orderNo: 'MKT-002',
    previousVipLevel: 0,
    product: SOLAR_ONE,
    startTime: '2026-08-14T00:00:00Z',
    status: 'IN_PROGRESS',
    vipExperience: '9000.50',
    vipLevel: 0,
    ...overrides,
  };
}
