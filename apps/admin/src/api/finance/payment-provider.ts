/** 已接入的支付协议提供方标识；银行路由和渠道身份必须结合提供方解释。 */
export const PaymentProviders = [
  'nekpay',
  'watchpay',
  'suppay',
  'shpay',
] as const;

/** 支付服务商协议标识：NekPay、WatchPay、Suppay 或 SHPay。 */
export type PaymentProvider = (typeof PaymentProviders)[number];
