import type { PaymentProvider } from './payment-provider';

import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace PaymentBankApi {
  export interface PaymentProviderBankCode {
    bankCode: string;
    provider: PaymentProvider;
  }

  export interface PaymentBank {
    enabled: boolean;
    id: string;
    name: string;
    providerBankCodes: PaymentProviderBankCode[];
    symbol: string;
  }

  export interface PaymentBankQuery extends PageParams {
    bankCode?: string;
    name?: string;
    provider?: PaymentProvider;
    symbol?: string;
  }

  export type PaymentBankInput = Pick<PaymentBank, 'enabled' | 'name'> & {
    providerBankCodes: PaymentProviderBankCode[];
  };

  export interface PaymentBankImport {
    banks: { bankCode: string; name: string }[];
    provider: PaymentProvider;
  }

  export interface PaymentBankImportResult {
    createdCount: number;
    mergedCount: number;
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
