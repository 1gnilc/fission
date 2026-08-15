const CATEGORY_CODE_PATTERN = /^[A-Z][A-Z0-9_]{0,63}$/u;
const DECIMAL_PATTERN = /^(?:0|[1-9]\d*)(?:\.\d{1,2})?$/u;
const CONTROL_CHARACTER_PATTERN = /\p{Cc}/u;
const EDGE_WHITESPACE_PATTERN = /^\s|\s$/u;

export function isValidMarketName(value: string) {
  return (
    value.length > 0 &&
    [...value].length <= 100 &&
    !/^\s+$/u.test(value) &&
    !EDGE_WHITESPACE_PATTERN.test(value) &&
    !CONTROL_CHARACTER_PATTERN.test(value)
  );
}

export function isValidCategoryCode(value: string) {
  return CATEGORY_CODE_PATTERN.test(value);
}

export function isValidProductAmount(value: string) {
  const amount = decimalHundredths(value);
  return amount !== undefined && amount >= 1 && amount <= 999_999_999_999;
}

export function isValidDailyEarningRate(value: string) {
  const rate = decimalHundredths(value);
  return rate !== undefined && rate >= 1 && rate <= 10_000;
}

function decimalHundredths(value: string) {
  const match = DECIMAL_PATTERN.exec(value);
  if (!match) return undefined;
  const [integer = '0', fraction = ''] = value.split('.');
  return Number(integer) * 100 + Number(fraction.padEnd(2, '0'));
}
