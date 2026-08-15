const MONEY_PATTERN = /^(\d+)(?:\.(\d{1,2}))?$/u;

export function parseNairaMinorUnits(value: string) {
  const match = MONEY_PATTERN.exec(value);
  if (!match) return undefined;
  const integer = match[1] ?? '0';
  const fraction = (match[2] ?? '').padEnd(2, '0');
  return BigInt(integer) * 100n + BigInt(fraction);
}

/** Formats a canonical decimal string without converting it to a floating point number. */
export function formatNairaString(value: string, locale: string) {
  const match = MONEY_PATTERN.exec(value);
  if (!match) return '₦0.00';

  const integer = match[1] ?? '0';
  const fraction = (match[2] ?? '').padEnd(2, '0');
  const parts = new Intl.NumberFormat(locale).formatToParts(1000);
  const group = parts.find((part) => part.type === 'group')?.value ?? ',';
  const currency =
    new Intl.NumberFormat(locale, {
      currency: 'NGN',
      currencyDisplay: 'narrowSymbol',
      style: 'currency',
    })
      .formatToParts(0)
      .find((part) => part.type === 'currency')?.value ?? '₦';
  const grouped = integer.replaceAll(/\B(?=(\d{3})+(?!\d))/gu, group);
  return `${currency}${grouped}${fraction ? '.' : ''}${fraction}`;
}
