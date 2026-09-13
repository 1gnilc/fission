import type { PaymentProvider } from '#/api/finance';

import { PaymentProviders } from '#/api/finance';
import { $t } from '#/locales';

const paymentProviderMessageKeys = {
  nekpay: 'page.finance.paymentProviders.nekpay',
  shpay: 'page.finance.paymentProviders.shpay',
  suppay: 'page.finance.paymentProviders.suppay',
  watchpay: 'page.finance.paymentProviders.watchpay',
} satisfies Record<PaymentProvider, string>;

const paymentProviderOptions = PaymentProviders.map((value) => ({
  label: $t(paymentProviderMessageKeys[value]),
  value,
}));

const defaultPaymentProvider = PaymentProviders[0];

export { defaultPaymentProvider, paymentProviderOptions };
