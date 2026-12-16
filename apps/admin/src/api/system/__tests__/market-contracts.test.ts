import type { MarketApi } from '../market';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  createProduct,
  createProductCategory,
  getProductCategoryList,
  getProductPage,
  removeProduct,
  removeProductCategory,
  updateProduct,
  updateProductCategory,
} from '../market';

const request = vi.hoisted(() => ({ post: vi.fn() }));

vi.mock('#/api/request', () => ({ requestClient: request }));

describe('market API contracts', () => {
  beforeEach(() => vi.clearAllMocks());

  it('uses distinct category and product administration operations', async () => {
    const category = { code: 'SOLAR', name: 'Solar' };
    const product = {
      amount: 100,
      categoryId: '1',
      dailyEarningRate: 1,
      image: 'images/solar.png',
      maxActiveOrders: 3,
      name: 'Solar One',
      periodDays: 30,
      priority: 0,
      status: 'ENABLED',
    } satisfies MarketApi.ProductCreateInput;

    await getProductCategoryList();
    await createProductCategory(category);
    await updateProductCategory({ ...category, id: '1' });
    await removeProductCategory('1');
    await getProductPage({ currentPage: 1, pageSize: 20 });
    await createProduct(product);
    await updateProduct({ ...product, id: '2' });
    await removeProduct('2');

    expect(request.post.mock.calls).toEqual([
      ['/market/category/list'],
      ['/market/category/create', category],
      ['/market/category/update', { ...category, id: '1' }],
      ['/market/category/remove/1'],
      ['/market/product/page', { currentPage: 1, pageSize: 20 }],
      ['/market/product/create', product],
      ['/market/product/update', { ...product, id: '2' }],
      ['/market/product/remove/2'],
    ]);
  });
});
