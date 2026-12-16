import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace MarketApi {
  export const ProductStatuses = ['DISABLED', 'ENABLED'] as const;
  export type ProductStatus = (typeof ProductStatuses)[number];

  export interface ProductCategory {
    code: string;
    createTime: string;
    id: string;
    name: string;
    updateTime: null | string;
  }

  export interface Product {
    amount: string;
    categoryCode: string;
    categoryId: string;
    categoryName: string;
    createTime: string;
    dailyEarningRate: string;
    id: string;
    image: string;
    imageUrl: string;
    maxActiveOrders: number;
    name: string;
    periodDays: number;
    priority: number;
    status: ProductStatus;
    updateTime: null | string;
  }

  export interface ProductQuery extends PageParams {
    categoryId?: string;
    name?: string;
    status?: ProductStatus;
  }

  export type ProductCategoryCreateInput = Pick<
    ProductCategory,
    'code' | 'name'
  >;
  export type ProductCategoryUpdateInput = Pick<ProductCategory, 'id'> &
    ProductCategoryCreateInput;

  export type ProductCreateInput = Omit<
    Pick<
      Product,
      | 'amount'
      | 'categoryId'
      | 'dailyEarningRate'
      | 'image'
      | 'maxActiveOrders'
      | 'name'
      | 'periodDays'
      | 'priority'
      | 'status'
    >,
    'amount' | 'dailyEarningRate'
  > & {
    amount: number;
    dailyEarningRate: number;
  };
  export type ProductUpdateInput = Pick<Product, 'id'> & ProductCreateInput;
}

export function getProductCategoryList() {
  return requestClient.post<MarketApi.ProductCategory[]>(
    '/market/category/list',
  );
}

export function createProductCategory(
  data: MarketApi.ProductCategoryCreateInput,
) {
  return requestClient.post<null>('/market/category/create', data);
}

export function updateProductCategory(
  data: MarketApi.ProductCategoryUpdateInput,
) {
  return requestClient.post<null>('/market/category/update', data);
}

export function removeProductCategory(id: string) {
  return requestClient.post<null>(
    `/market/category/remove/${encodeURIComponent(id)}`,
  );
}

export function getProductPage(params?: MarketApi.ProductQuery) {
  return requestClient.post<PageResult<MarketApi.Product>>(
    '/market/product/page',
    params,
  );
}

export function createProduct(data: MarketApi.ProductCreateInput) {
  return requestClient.post<null>('/market/product/create', data);
}

export function updateProduct(data: MarketApi.ProductUpdateInput) {
  return requestClient.post<null>('/market/product/update', data);
}

export function removeProduct(id: string) {
  return requestClient.post<null>(
    `/market/product/remove/${encodeURIComponent(id)}`,
  );
}
