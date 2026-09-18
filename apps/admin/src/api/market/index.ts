import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace MarketApi {
  /** 收益产品状态：ENABLED 允许新购买，DISABLED 停止新购买；已有订单的收益处理不由此状态阻断。 */
  export const ProductStatuses = ['DISABLED', 'ENABLED'] as const;
  /** 收益产品启用状态：ENABLED 可展示购买，DISABLED 禁止新购。 */
  export type ProductStatus = (typeof ProductStatuses)[number];

  /** 收益产品分类资料。 */
  export interface ProductCategory {
    /** 唯一业务编码。 */
    code: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 名称。 */
    name: string;
    /** 最后修改时间，ISO 8601 UTC 时间；尚未修改时为 null。 */
    updateTime: null | string;
  }

  /** 管理员维护的收益产品资料；已被购买产品的本金、期限和收益率不能修改。 */
  export interface Product {
    /** 购买该产品所需本金，NGN 十进制字符串，输出至少两位小数；本金不可通过收益转出取回。 */
    amount: string;
    /** 收益产品分类的业务编码。 */
    categoryCode: string;
    /** 收益产品分类 ID，以十进制字符串传输。 */
    categoryId: string;
    /** 收益产品分类名称。 */
    categoryName: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 产品默认每日收益率，百分数的十进制字符串，例如 1.00 表示 1%；客户覆盖值可替代该值参与收益计算。 */
    dailyEarningRate: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 受管图片对象键。 */
    imageObjectKey: string;
    /** 图片访问地址。 */
    imageUrl: string;
    /** 产品等级，与推荐层级无关。 */
    level: number;
    /** 收益产品名称。 */
    name: string;
    /** 购买后订单持续天数；非工作日仍消耗期限。 */
    periodDays: number;
    /** 产品启用状态，禁用只影响后续购买。 */
    status: ProductStatus;
    /** 最后修改时间，ISO 8601 UTC 时间；尚未修改时为 null。 */
    updateTime: null | string;
  }

  /** 收益产品分页筛选条件。 */
  export interface ProductQuery extends PageParams {
    /** 按收益产品分类 ID 筛选；省略时不限定。 */
    categoryId?: string;
    /** 按收益产品名称筛选；省略时不限定。 */
    name?: string;
    /** 按产品启用状态筛选；省略时不限定。 */
    status?: ProductStatus;
  }

  /** 收益产品分类创建输入，沿用分类编码与名称契约。 */
  export type ProductCategoryCreateInput = Pick<
    ProductCategory,
    'code' | 'name'
  >;
  /** 收益产品分类更新输入，增加被更新分类的 ID。 */
  export type ProductCategoryUpdateInput = Pick<ProductCategory, 'id'> &
    ProductCategoryCreateInput;

  /** 收益产品创建输入，金额使用 NGN 十进制字符串，收益率使用百分数。 */
  export type ProductCreateInput = Pick<
    Product,
    | 'amount'
    | 'categoryId'
    | 'dailyEarningRate'
    | 'imageObjectKey'
    | 'level'
    | 'name'
    | 'periodDays'
    | 'status'
  >;
  /** 收益产品更新输入；已有购买记录时本金、期限和默认收益率保持不变。 */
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
