import { Decimal } from '@vben/utils/decimal';
import {
  DEFAULT_DECIMAL_PLACES,
  toPlainString,
} from '@vben/utils/decimal-utils';

/** Currency display only; numeric validation and calculation belong to callers. */
export function formatNairaString(value: string, locale: string) {
  const amount = toPlainString(new Decimal(value));
  return new Intl.NumberFormat(locale, {
    currency: 'NGN',
    currencyDisplay: 'narrowSymbol',
    minimumFractionDigits: DEFAULT_DECIMAL_PLACES,
    maximumFractionDigits: DEFAULT_DECIMAL_PLACES,
    style: 'currency',
  }).format(amount);
}

export function formatWholeNairaString(value: string, locale: string) {
  const amount = toPlainString(new Decimal(value), 0);
  return new Intl.NumberFormat(locale, {
    currency: 'NGN',
    currencyDisplay: 'narrowSymbol',
    minimumFractionDigits: 0,
    maximumFractionDigits: 0,
    style: 'currency',
  }).format(amount);
}
