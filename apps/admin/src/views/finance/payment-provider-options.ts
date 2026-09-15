import type { PaymentProvider } from '#/api/finance';

import { PaymentProviders } from '#/api/finance';
import { $t } from '#/locales';

const paymentProviderMessageKeys = {
  nekpay: 'finance.paymentProviders.nekpay',
  shpay: 'finance.paymentProviders.shpay',
  suppay: 'finance.paymentProviders.suppay',
  watchpay: 'finance.paymentProviders.watchpay',
} satisfies Record<PaymentProvider, string>;

const paymentProviderOptions = PaymentProviders.map((value) => ({
  label: $t(paymentProviderMessageKeys[value]),
  value,
}));

const defaultPaymentProvider = PaymentProviders[0];

export { defaultPaymentProvider, paymentProviderOptions };
