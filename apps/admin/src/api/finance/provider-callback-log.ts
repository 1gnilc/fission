import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace ProviderCallbackLogApi {
  export type ProviderCallbackLogResult =
    | 'APPLIED'
    | 'CONFLICT'
    | 'DUPLICATE'
    | 'INVALID'
    | 'PROCESSING_FAILED'
    | 'RECORDED';

  export type PaymentSubTransactionType = 'INITIAL' | 'REPEAT';

  export type PaymentSubTransactionOutcome = 'FAILED' | 'SUCCEEDED';

  export interface ProviderCallbackLog {
    amount: null | string;
    providerAmount: null | string;
    contentType: null | string;
    createTime: string;
    httpStatus: number;
    id: string;
    message: string;
    paymentSubTransactionId: null | string;
    paymentNo: null | string;
    paymentType: null | PaymentSubTransactionType;
    outcome: null | PaymentSubTransactionOutcome;
    result: ProviderCallbackLogResult;
    truncated: boolean;
    transactionNo: string;
  }
}

export function getProviderCallbackLogPage(
  data: PageParams & { transactionNo?: string },
) {
  return requestClient.post<
    PageResult<ProviderCallbackLogApi.ProviderCallbackLog>
  >('/provider-callback-log/page', data);
}

export function getProviderCallbackPayload(id: string) {
  return requestClient.post<{
    contentType: null | string;
    id: string;
    payload: string;
    truncated: boolean;
  }>(`/provider-callback-log/payload/${encodeURIComponent(id)}`);
}
