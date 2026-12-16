import type { Component } from 'vue';

import type { ProductLedgerEntry, ProductOrder } from '#/api/core';

import { enableAutoUnmount, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { setCurrentTimezone } from '@vben/utils';

import { createPinia, setActivePinia } from 'pinia';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { getProductLedgerEntryPage, getProductOrderPage } from '#/api/core';
import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import ProductLedgerView from '#/views/market/product-ledger.vue';
import ProductOrdersView from '#/views/market/product-orders.vue';

vi.mock('#/api/core', async (importOriginal) => {
  const actual = await importOriginal<typeof import('#/api/core')>();
  return {
    ...actual,
    getProductLedgerEntryPage: vi.fn(),
    getProductOrderPage: vi.fn(),
  };
});

const mocks = {
  getProductLedgerEntryPage: vi.mocked(getProductLedgerEntryPage),
  getProductOrderPage: vi.mocked(getProductOrderPage),
};

enableAutoUnmount(afterEach);

describe('market subpages', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    setCurrentTimezone('Asia/Shanghai');
    mocks.getProductOrderPage.mockResolvedValue(page(ORDERS));
    mocks.getProductLedgerEntryPage.mockResolvedValue(page(LEDGER));
  });

  afterEach(() => setCurrentTimezone());

  it('shows Customer Product orders with current Product data and expiry status', async () => {
    const wrapper = await mountView(
      ProductOrdersView,
      '/market/product-orders',
    );

    await vi.waitFor(() => {
      expect(wrapper.findAll('.product-orders-page__order')).toHaveLength(2);
    });
    expect(wrapper.get('.product-orders-page__summary').text()).toContain(
      '₦25.00',
    );
    expect(
      wrapper.findAll('.product-orders-page__order-number')[0]?.text(),
    ).toBe('MKT-001');
    expect(
      wrapper.findAll('.product-orders-page__status')[0]?.text(),
    ).toContain('In progress');
    expect(
      wrapper.findAll('.product-orders-page__status')[1]?.text(),
    ).toContain('Expired');
    expect(
      wrapper.findAll('.product-orders-page__product-title')[0]?.text(),
    ).toBe('Solar One');
    expect(
      wrapper
        .findAll('.product-orders-page__product-art img')[0]
        ?.attributes('src'),
    ).toBe('https://example.test/solar-one.png');
    expect(wrapper.get('.product-orders-page__figures').text()).toContain(
      '₦3,000.00',
    );
    expect(
      wrapper.findAll('.product-orders-page__schedule')[0]?.text(),
    ).toContain('2026-08-14 16:00:00');
    expect(
      wrapper.findAll('.product-orders-page__schedule')[0]?.text(),
    ).not.toContain('UTC');
  });

  it('shows Product ledger direction and filters by Product query', async () => {
    const wrapper = await mountView(
      ProductLedgerView,
      '/market/product-ledger?productId=product-1',
    );

    await vi.waitFor(() => {
      expect(wrapper.findAll('.product-ledger-page__entry')).toHaveLength(3);
    });
    expect(mocks.getProductLedgerEntryPage).toHaveBeenCalledWith({
      currentPage: 1,
      pageSize: 100,
      productId: 'product-1',
    });
    expect(
      wrapper.findAll('.product-ledger-page__entry--earning'),
    ).toHaveLength(1);
    expect(
      wrapper.findAll('.product-ledger-page__entry--transfer-in'),
    ).toHaveLength(1);
    expect(
      wrapper.findAll('.product-ledger-page__entry--transfer-out'),
    ).toHaveLength(1);
    expect(wrapper.findAll('.product-ledger-page__amount')[0]?.text()).toBe(
      '+₦15.00',
    );
    expect(wrapper.findAll('.product-ledger-page__amount')[2]?.text()).toBe(
      '−₦5.00',
    );
    expect(wrapper.text()).toContain('Earning');
    expect(wrapper.findAll('.product-ledger-page__bonus')).toHaveLength(1);
    expect(wrapper.get('.product-ledger-page__bonus').text()).toContain(
      'Includes a VIP bonus of ₦3.00',
    );
    expect(wrapper.text()).not.toContain('%');
    expect(wrapper.text()).toContain('Principal transfer in');
    expect(wrapper.text()).toContain('Solar One');
    expect(
      wrapper
        .findAll('.product-ledger-page__entry')
        .map((entry) => entry.get('dd').text()),
    ).toEqual(['Order MKT-001', 'Order MKT-001', 'Order MKT-000']);
    expect(wrapper.findAll('.product-ledger-page__entry-time')[0]?.text()).toBe(
      '2026-08-15 16:00:00',
    );
    expect(wrapper.text()).not.toContain('UTC');
  });

  it('omits the bonus line for earnings without a posted bonus', async () => {
    mocks.getProductLedgerEntryPage.mockResolvedValue(
      page(LEDGER.map((entry) => ({ ...entry, vipBonusAmount: '0.00' }))),
    );
    const wrapper = await mountView(
      ProductLedgerView,
      '/market/product-ledger',
    );
    await vi.waitFor(() => expect(wrapper.text()).toContain('+₦15.00'));
    expect(wrapper.find('.product-ledger-page__bonus').exists()).toBe(false);
  });

  it('loads every Product order and ledger page', async () => {
    mocks.getProductOrderPage
      .mockResolvedValueOnce(page(ORDERS.slice(0, 1), 1, 2))
      .mockResolvedValueOnce(page(ORDERS.slice(1), 2, 2));
    const orders = await mountView(ProductOrdersView, '/market/product-orders');
    await vi.waitFor(() => {
      expect(orders.findAll('.product-orders-page__order')).toHaveLength(2);
    });
    expect(mocks.getProductOrderPage).toHaveBeenNthCalledWith(2, {
      currentPage: 2,
      pageSize: 100,
    });
    orders.unmount();

    mocks.getProductLedgerEntryPage
      .mockResolvedValueOnce(page(LEDGER.slice(0, 1), 1, 2))
      .mockResolvedValueOnce(page(LEDGER.slice(1), 2, 2));
    const ledger = await mountView(
      ProductLedgerView,
      '/market/product-ledger?productId=product-1',
    );
    await vi.waitFor(() => {
      expect(ledger.findAll('.product-ledger-page__entry')).toHaveLength(3);
    });
    expect(mocks.getProductLedgerEntryPage).toHaveBeenNthCalledWith(2, {
      currentPage: 2,
      pageSize: 100,
      productId: 'product-1',
    });
  });

  async function mountView(component: Component, path: string) {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component, path: '/:pathMatch(.*)*' }],
    });
    await router.push(path);
    await router.isReady();
    const i18n = await setupI18n(createApp({}));

    return mount(component, {
      global: { plugins: [pinia, router, i18n], stubs: { NavBar: true } },
    });
  }
});

const PRODUCT = {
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
  priority: 1,
  status: 'ENABLED' as const,
};

const ORDERS: ProductOrder[] = [
  {
    amount: '3000.00',
    completedDays: 2,
    createTime: '2026-08-14T08:00:00Z',
    earnedAmount: '20.00',
    earningBalance: '15.00',
    endTime: '2026-09-13T00:00:00Z',
    id: 'order-1',
    lastEarning: '10.00',
    lastEarningDate: '2026-08-15',
    orderNo: 'MKT-001',
    product: PRODUCT,
    startTime: '2026-08-14T08:00:00Z',
    status: 'IN_PROGRESS',
  },
  {
    amount: '3000.00',
    completedDays: 1,
    createTime: '2026-07-01T08:00:00Z',
    earnedAmount: '5.00',
    earningBalance: '0.00',
    endTime: '2026-07-31T00:00:00Z',
    id: 'order-0',
    lastEarning: '5.00',
    lastEarningDate: '2026-07-01',
    orderNo: 'MKT-000',
    product: { ...PRODUCT, name: 'Solar One Renamed' },
    startTime: '2026-07-01T08:00:00Z',
    status: 'EXPIRED',
  },
];

const LEDGER: ProductLedgerEntry[] = [
  {
    amount: '15.00',
    createTime: '2026-08-15T08:00:00Z',
    id: 'ledger-3',
    orderId: 'order-1',
    orderNo: 'MKT-001',
    product: PRODUCT,
    type: 'EARNING',
    vipBonusAmount: '3.00',
    workDate: '2026-08-15',
  },
  {
    amount: '3000.00',
    createTime: '2026-08-14T08:00:00Z',
    id: 'ledger-1',
    orderId: 'order-1',
    orderNo: 'MKT-001',
    product: PRODUCT,
    type: 'TRANSFER_IN',
    vipBonusAmount: '0.00',
    workDate: null,
  },
  {
    amount: '5.00',
    createTime: '2026-08-16T08:00:00Z',
    id: 'ledger-4',
    orderId: 'order-0',
    orderNo: 'MKT-000',
    product: PRODUCT,
    type: 'TRANSFER_OUT',
    vipBonusAmount: '0.00',
    workDate: null,
  },
];

function page<T>(list: T[], currentPage = 1, totalPage = 1) {
  return {
    currentPage,
    list,
    pageSize: 100,
    totalCount: list.length,
    totalPage,
  };
}
