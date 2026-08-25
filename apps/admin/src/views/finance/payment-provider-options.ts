import { FinanceApi } from '#/api';
import { $t } from '#/locales';

const paymentProviderMessageKeys = {
  nekpay: 'page.finance.paymentProviders.nekpay',
  suppay: 'page.finance.paymentProviders.suppay',
  watchpay: 'page.finance.paymentProviders.watchpay',
} satisfies Record<FinanceApi.PaymentProvider, string>;

const paymentProviderOptions = FinanceApi.PaymentProviders.map((value) => ({
  label: $t(paymentProviderMessageKeys[value]),
  value,
}));

const paymentChannelProviderOptions = paymentProviderOptions.filter(
  ({ value }) => value !== 'suppay',
);

const defaultPaymentProvider = FinanceApi.PaymentProviders[0];

export {
  defaultPaymentProvider,
  paymentChannelProviderOptions,
  paymentProviderOptions,
};
