const AMOUNT_PATTERN = /^(?:0|[1-9]\d{0,16})(?:\.\d{1,2}0*)?$/u;

export const NON_NEGATIVE_AMOUNT_PATTERN = AMOUNT_PATTERN;
export const POSITIVE_AMOUNT_PATTERN =
  /^(?!0(?:\.0+)?$)(?:0|[1-9]\d{0,16})(?:\.\d{1,2}0*)?$/u;

export function canonicalizeAmount(value: string) {
  if (!NON_NEGATIVE_AMOUNT_PATTERN.test(value)) return undefined;
  const [integer = '0', fraction = ''] = value.split('.');
  const effectiveFraction = fraction.replace(/0+$/u, '');
  return `${integer}.${effectiveFraction.padEnd(2, '0')}`;
}
