const CATEGORY_CODE_PATTERN = /^[A-Za-z][A-Za-z0-9_]{0,63}$/u;
const CONTROL_CHARACTER_PATTERN = /\p{Cc}/u;
const EDGE_WHITESPACE_PATTERN = /^\s|\s$/u;

/** 按 Unicode 码点限制名称长度，拒绝边界空白和控制字符；校验不改变用户提交的名称。 */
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
