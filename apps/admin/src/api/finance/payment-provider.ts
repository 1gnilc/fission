export const PaymentProviders = [
  'nekpay',
  'watchpay',
  'suppay',
  'shpay',
] as const;

export type PaymentProvider = (typeof PaymentProviders)[number];
