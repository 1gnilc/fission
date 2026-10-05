import { FinanceApi } from '#/api';
import { $t } from '#/locales';

const paymentProviderMessageKeys = {
  allpay: 'page.finance.paymentProviders.allpay',
  dxpay: 'page.finance.paymentProviders.dxpay',
  kakapay: 'page.finance.paymentProviders.kakapay',
  xingqiupay: 'page.finance.paymentProviders.xingqiupay',
  nekpay: 'page.finance.paymentProviders.nekpay',
  shpay: 'page.finance.paymentProviders.shpay',
  suppay: 'page.finance.paymentProviders.suppay',
  watchpay: 'page.finance.paymentProviders.watchpay',
} satisfies Record<FinanceApi.PaymentProvider, string>;

const paymentProviderOptions = FinanceApi.PaymentProviders.map((value) => ({
  label: $t(paymentProviderMessageKeys[value]),
  value,
}));

const defaultPaymentProvider = FinanceApi.PaymentProviders[0];

export { defaultPaymentProvider, paymentProviderOptions };
