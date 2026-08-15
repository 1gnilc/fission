const MONEY_PATTERN = /^(\d+)(?:\.(\d{1,2}))?$/u;
const PERCENTAGE_PATTERN = /^(\d+)(?:\.(\d{1,2}))?$/u;

function parseScaled(value: string, pattern: RegExp) {
  const match = pattern.exec(value);
  if (!match) throw new TypeError('Invalid decimal value.');
  return (
    BigInt(match[1] ?? '0') * 100n + BigInt((match[2] ?? '').padEnd(2, '0'))
  );
}

function formatCents(value: bigint) {
  if (value < 0n) throw new RangeError('Money cannot be negative.');
  const integer = value / 100n;
  const fraction = (value % 100n).toString().padStart(2, '0');
  return `${integer}.${fraction}`;
}

export function addMoneyStrings(left: string, right: string) {
  return formatCents(
    parseScaled(left, MONEY_PATTERN) + parseScaled(right, MONEY_PATTERN),
  );
}

export function subtractMoneyStrings(left: string, right: string) {
  return formatCents(
    parseScaled(left, MONEY_PATTERN) - parseScaled(right, MONEY_PATTERN),
  );
}

export function compareMoneyStrings(left: string, right: string) {
  const difference =
    parseScaled(left, MONEY_PATTERN) - parseScaled(right, MONEY_PATTERN);
  if (difference === 0n) return 0;
  return difference < 0n ? -1 : 1;
}

export function multiplyMoneyByPercentage(amount: string, rate: string) {
  const numerator =
    parseScaled(amount, MONEY_PATTERN) * parseScaled(rate, PERCENTAGE_PATTERN);
  return formatCents((numerator + 5000n) / 10_000n);
}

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
