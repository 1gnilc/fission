import type { Product, ProductCustomerSummary, ProductOrder } from '#/api/core';

import { mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  completeWork,
  getProductList,
  getProductSummaryList,
  getWorkConfig,
  purchaseProduct,
  transferProductEarnings,
} from '#/api/core';
import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences } from '#/stores';
import MarketView from '#/views/market/index.vue';

vi.mock('#/api/core', async (importOriginal) => {
  const actual = await importOriginal<typeof import('#/api/core')>();
  return {
    ...actual,
    completeWork: vi.fn(),
    getProductList: vi.fn(),
    getProductSummaryList: vi.fn(),
    getWorkConfig: vi.fn(),
    purchaseProduct: vi.fn(),
    transferProductEarnings: vi.fn(),
  };
});

const mocks = {
  completeWork: vi.mocked(completeWork),
  getProductList: vi.mocked(getProductList),
  getProductSummaryList: vi.mocked(getProductSummaryList),
  getWorkConfig: vi.mocked(getWorkConfig),
  purchaseProduct: vi.mocked(purchaseProduct),
  transferProductEarnings: vi.mocked(transferProductEarnings),
};

describe('market view', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.getProductList.mockResolvedValue(PRODUCTS);
    mocks.getProductSummaryList.mockResolvedValue(SUMMARIES);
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
    mocks.purchaseProduct.mockResolvedValue(order('order-2'));
    mocks.completeWork.mockResolvedValue(order('order-1'));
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
    expect(wrapper.text()).toContain(
      'Work days: Monday, Tuesday, Wednesday, Thursday, Friday, Saturday',
    );
  });

  it('does not complete work outside the configured weekdays', async () => {
    mocks.getWorkConfig.mockResolvedValueOnce({
      allowedWeekdays: ['MONDAY', 'TUESDAY'],
      workAllowed: false,
    });
    const { wrapper } = await mountView(true);

    await vi.waitFor(() => {
      expect(wrapper.findAll('.market-page__plan')).toHaveLength(2);
    });

    const action = wrapper.findAll('.market-page__action')[0];
    expect(action?.text()).toContain('Work is unavailable today');
    expect(action?.attributes('disabled')).toBeDefined();
    await action?.trigger('click');
    expect(mocks.completeWork).not.toHaveBeenCalled();
  });

  it('purchases with the payment password and completes work on the active order', async () => {
    const { auth, wrapper } = await mountView(true);
    vi.spyOn(auth, 'getUserInfo').mockResolvedValue(CUSTOMER);

    await vi.waitFor(() => {
      expect(wrapper.findAll('.market-page__plan')).toHaveLength(2);
    });
    await wrapper.findAll('.market-page__action')[1]?.trigger('click');
    wrapper
      .getComponent({ name: 'VanNumberKeyboard' })
      .vm.$emit('update:modelValue', '123456');

    await vi.waitFor(() => {
      expect(mocks.purchaseProduct).toHaveBeenCalledWith('product-2', '123456');
    });

    await wrapper.findAll('.market-page__action')[0]?.trigger('click');
    await vi.waitFor(() => {
      expect(mocks.completeWork).toHaveBeenCalledWith('order-1');
    });
  });

  it('transfers a partial earning amount from the selected order', async () => {
    const { auth, wrapper } = await mountView(true);
    vi.spyOn(auth, 'getUserInfo').mockResolvedValue(CUSTOMER);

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

  async function mountView(authenticated: boolean) {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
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
            template: '<section v-if="show"><slot /></section>',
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
    return { auth, router, wrapper };
  }
});

const PRODUCTS: Product[] = [
  {
    amount: '3000.00',
    categoryCode: 'SOLAR',
    categoryId: 'category-1',
    categoryName: 'Solar Products',
    dailyEarningRate: '0.50',
    id: 'product-1',
    imageObjectKey: 'images/solar-one.png',
    imageUrl: 'https://example.test/solar-one.png',
    level: 1,
    name: 'Solar One',
    periodDays: 30,
    status: 'ENABLED',
  },
  {
    amount: '5000.00',
    categoryCode: 'SOLAR',
    categoryId: 'category-1',
    categoryName: 'Solar Products',
    dailyEarningRate: '0.75',
    id: 'product-2',
    imageObjectKey: 'images/solar-two.png',
    imageUrl: 'https://example.test/solar-two.png',
    level: 2,
    name: 'Solar Two',
    periodDays: 60,
    status: 'ENABLED',
  },
];

const CUSTOMER = {
  balance: '0.00',
  currency: 'NGN',
  depositTotal: '0.00',
  invitationCode: '123456',
  paymentPasswordSet: false,
  withdrawTotal: '0.00',
  dialCode: '234',
  nickname: 'Customer',
  phone: '8012345678',
};

const SUMMARIES: ProductCustomerSummary[] = [
  {
    activeOrderId: 'order-1',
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
  },
];

function order(id: string): ProductOrder {
  const product = PRODUCTS[0];
  if (!product) throw new Error('Product fixture is missing');
  return {
    amount: '3000.00',
    completedDays: 1,
    createTime: '2026-08-14T00:00:00Z',
    earnedAmount: '15.00',
    earningBalance: '15.00',
    endTime: '2026-09-13T00:00:00Z',
    id,
    lastEarning: '15.00',
    lastEarningDate: '2026-08-14',
    orderNo: 'MKT-001',
    product,
    startTime: '2026-08-14T00:00:00Z',
    status: 'IN_PROGRESS',
  };
}
