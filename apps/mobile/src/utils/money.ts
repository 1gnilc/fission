const DECIMAL_PATTERN = /^(\d+)(?:\.(\d+))?$/u;

function parseDecimalParts(value: string) {
  const match = DECIMAL_PATTERN.exec(value);
  if (!match) return undefined;
  const fraction = (match[2] ?? '').replace(/0+$/u, '');
  if (fraction.length > 2) return undefined;
  return {
    fraction: fraction.padEnd(2, '0'),
    integer: match[1] ?? '0',
  };
}

function parseScaled(value: string) {
  const parts = parseDecimalParts(value);
  if (!parts) throw new TypeError('Invalid decimal value.');
  return BigInt(parts.integer) * 100n + BigInt(parts.fraction);
}

function formatCents(value: bigint) {
  if (value < 0n) throw new RangeError('Money cannot be negative.');
  const integer = value / 100n;
  const fraction = (value % 100n).toString().padStart(2, '0');
  return `${integer}.${fraction}`;
}

function parseWholeUnits(value: string) {
  const scaled = parseScaled(value);
  if (scaled % 100n !== 0n) {
    throw new TypeError('Money must use whole units.');
  }
  return scaled / 100n;
}

export function addMoneyStrings(left: string, right: string) {
  return formatCents(parseScaled(left) + parseScaled(right));
}

export function subtractMoneyStrings(left: string, right: string) {
  return formatCents(parseScaled(left) - parseScaled(right));
}

export function compareMoneyStrings(left: string, right: string) {
  const difference = parseScaled(left) - parseScaled(right);
  if (difference === 0n) return 0;
  return difference < 0n ? -1 : 1;
}

export function multiplyMoneyByPercentage(amount: string, rate: string) {
  const numerator = parseScaled(amount) * parseScaled(rate);
  return formatCents((numerator + 5000n) / 10_000n);
}

/** 按百分比直接四舍五入到整数元，避免先按分取整造成二次舍入。 */
export function multiplyMoneyByPercentageToWholeUnits(
  amount: string,
  rate: string,
) {
  const numerator = parseWholeUnits(amount) * parseScaled(rate);
  return ((numerator + 5000n) / 10_000n).toString();
}

export function subtractWholeMoneyStrings(left: string, right: string) {
  const result = parseWholeUnits(left) - parseWholeUnits(right);
  if (result < 0n) throw new RangeError('Money cannot be negative.');
  return result.toString();
}

export function parseNairaMinorUnits(value: string) {
  const parts = parseDecimalParts(value);
  if (!parts) return undefined;
  return BigInt(parts.integer) * 100n + BigInt(parts.fraction);
}

/** Formats a decimal string without converting it to a floating point number. */
export function formatNairaString(value: string, locale: string) {
  const decimal = parseDecimalParts(value);
  if (!decimal) return '₦0.00';

  const { fraction, integer } = decimal;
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

/** 格式化 Withdrawal 整数金额，零小数输入也不展示小数位。 */
export function formatWholeNairaString(value: string, locale: string) {
  parseWholeUnits(value);
  return formatNairaString(value, locale).replace(/\.00$/u, '');
}
