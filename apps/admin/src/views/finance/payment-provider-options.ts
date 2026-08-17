import { FinanceApi } from '#/api';
import { $t } from '#/locales';

const paymentProviderMessageKeys = {
  nekpay: 'page.finance.paymentProviders.nekpay',
} satisfies Record<FinanceApi.PaymentProvider, string>;

const paymentProviderOptions = FinanceApi.PaymentProviders.map((value) => ({
  label: $t(paymentProviderMessageKeys[value]),
  value,
}));

const defaultPaymentProvider = FinanceApi.PaymentProviders[0];

export { defaultPaymentProvider, paymentProviderOptions };
