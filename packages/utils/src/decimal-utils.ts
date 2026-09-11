import { Decimal } from './decimal';

export const DEFAULT_DECIMAL_PLACES = 2;

export function hasAtMostDecimalPlaces(
  value: Decimal | null | undefined,
  decimalPlaces = DEFAULT_DECIMAL_PLACES,
): boolean {
  if (!Number.isInteger(decimalPlaces) || decimalPlaces < 0) {
    throw new RangeError('Decimal places must be a non-negative integer.');
  }
  return (
    value !== null &&
    value !== undefined &&
    value.isFinite() &&
    value.decimalPlaces() <= decimalPlaces
  );
}

export function format(
  value: Decimal,
  decimalPlaces = DEFAULT_DECIMAL_PLACES,
): Decimal {
  if (!hasAtMostDecimalPlaces(value, decimalPlaces)) {
    throw new RangeError(
      'Value must be finite and fit the requested decimal places.',
    );
  }
  return value.toDecimalPlaces(decimalPlaces, Decimal.ROUND_DOWN);
}

export function toPlainString(
  value: Decimal,
  decimalPlaces = DEFAULT_DECIMAL_PLACES,
): `${number}` {
  return format(value, decimalPlaces).toFixed(decimalPlaces) as `${number}`;
}

export function toTrimmedString(
  value: Decimal,
  decimalPlaces = DEFAULT_DECIMAL_PLACES,
): `${number}` {
  const decimal = format(value, decimalPlaces);
  return decimal.toFixed(decimal.decimalPlaces()) as `${number}`;
}
