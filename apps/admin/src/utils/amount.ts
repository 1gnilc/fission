const AMOUNT_PATTERN = /^(?:0|[1-9]\d{0,16})(?:\.\d{1,2}0*)?$/u;

export const NON_NEGATIVE_AMOUNT_PATTERN = AMOUNT_PATTERN;
export const POSITIVE_AMOUNT_PATTERN =
  /^(?!0(?:\.0+)?$)(?:0|[1-9]\d{0,16})(?:\.\d{1,2}0*)?$/u;
export const POSITIVE_INTEGER_AMOUNT_PATTERN =
  /^(?!0(?:\.0+)?$)(?:0|[1-9]\d{0,16})(?:\.0+)?$/u;

export function canonicalizeAmount(value: string) {
  if (!NON_NEGATIVE_AMOUNT_PATTERN.test(value)) return undefined;
  const [integer = '0', fraction = ''] = value.split('.');
  const effectiveFraction = fraction.replace(/0+$/u, '');
  return `${integer}.${effectiveFraction.padEnd(2, '0')}`;
}

/** 接受零小数形式，并规范化为整数金额文本。 */
export function canonicalizePositiveIntegerAmount(value: string) {
  if (!POSITIVE_INTEGER_AMOUNT_PATTERN.test(value)) return undefined;
  return value.split('.')[0];
}
