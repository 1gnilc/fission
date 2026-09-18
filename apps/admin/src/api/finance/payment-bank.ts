import type { PaymentProvider } from './payment-provider';

import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace PaymentBankApi {
  /** 某家支付银行在一个服务商中的路由编码。 */
  export interface PaymentProviderBankCode {
    /** 服务商内部的银行路由编码；须与 provider 一起解释。 */
    bankCode: string;
    /** 支付服务商协议标识。 */
    provider: PaymentProvider;
  }

  /** 跨服务商共享的银行身份；路由编码单独按服务商管理。 */
  export interface PaymentBank {
    /** 是否启用。 */
    enabled: boolean;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 银行显示名称。 */
    name: string;
    /** 各服务商对应的银行路由编码列表。 */
    providerBankCodes: PaymentProviderBankCode[];
    /** 服务端由名称派生的银行合并标识，与显示名称及路由编码不同。 */
    symbol: string;
  }

  /** 支付银行分页筛选条件。 */
  export interface PaymentBankQuery extends PageParams {
    /** 按服务商银行路由编码筛选；省略时不限定。 */
    bankCode?: string;
    /** 按银行名称筛选；省略时不限定。 */
    name?: string;
    /** 按路由编码所属服务商筛选；省略时不限定。 */
    provider?: PaymentProvider;
    /** 按服务端银行合并标识筛选；省略时不限定。 */
    symbol?: string;
  }

  /** 支付银行维护输入；合并标识由服务端从名称派生。 */
  export type PaymentBankInput = {
    /** 该银行的服务商路由编码配置列表。 */
    providerBankCodes: PaymentProviderBankCode[];
  } & Pick<PaymentBank, 'enabled' | 'name'>;

  /** 向指定服务商导入银行名称和路由编码，按银行合并身份复用记录。 */
  export interface PaymentBankImport {
    /** 待导入的银行行列表。 */
    banks: {
      /** 所选服务商的银行路由编码，字符串保留前导零。 */
      bankCode: string;
      /** 银行显示名称，服务端据此派生合并标识。 */
      name: string;
    }[];
    /** 支付服务商协议标识。 */
    provider: PaymentProvider;
  }

  /** 银行导入结果，分别报告新增、合并和无需变更的数量。 */
  export interface PaymentBankImportResult {
    /** 本次新增的银行数量。 */
    createdCount: number;
    /** 本次向已有银行补充所选服务商路由的银行数量；已有不同路由会拒绝导入，不覆盖原编码。 */
    mergedCount: number;
    /** 去重后银行与所选服务商路由均已存在且相同的数量。 */
    unchangedCount: number;
  }
}

export function getPaymentBanks() {
  return requestClient.post<PaymentBankApi.PaymentBank[]>('/payment-bank/list');
}

export function getPaymentBankPage(data: PaymentBankApi.PaymentBankQuery) {
  return requestClient.post<PageResult<PaymentBankApi.PaymentBank>>(
    '/payment-bank/page',
    data,
  );
}

export function createPaymentBank(data: PaymentBankApi.PaymentBankInput) {
  return requestClient.post<string>('/payment-bank/create', data);
}

export function updatePaymentBank(
  id: string,
  data: PaymentBankApi.PaymentBankInput,
) {
  return requestClient.post<null>(
    `/payment-bank/update/${encodeURIComponent(id)}`,
    data,
  );
}

export function importPaymentBanks(data: PaymentBankApi.PaymentBankImport) {
  return requestClient.post<PaymentBankApi.PaymentBankImportResult>(
    '/payment-bank/import',
    data,
  );
}
