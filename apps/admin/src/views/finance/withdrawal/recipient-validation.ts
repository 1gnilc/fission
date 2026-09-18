// 与 Server 的 ClientBusinessStringRules 对齐，按 Unicode 码点计长并使用 Java 空白集合，不擅自改写收款信息。
const CONTROL_OR_FORMAT_CHARACTER_CLASS = String.raw`[\p{Cc}\p{Cf}]`;
const CONTROL_OR_FORMAT_CHARACTER_PATTERN = new RegExp(
  CONTROL_OR_FORMAT_CHARACTER_CLASS,
  'u',
);
const JAVA_WHITESPACE_CHARACTERS = new Set([
  '\u0009',
  '\u000A',
  '\u000B',
  '\u000C',
  '\u000D',
  '\u0020',
  '\u1680',
  '\u2000',
  '\u2001',
  '\u2002',
  '\u2003',
  '\u2004',
  '\u2005',
  '\u2006',
  '\u2008',
  '\u2009',
  '\u200A',
  '\u2028',
  '\u2029',
  '\u205F',
  '\u3000',
  '\u001C',
  '\u001D',
  '\u001E',
  '\u001F',
]);

/** 协议值仅校验码点长度和边界空白，保留中间字符；不能套用展示名称的空白折叠规则。 */
export function isValidRecipientProtocolValue(
  value: string,
  maximumCodePoints: number,
) {
  const codePoints = [...value];
  return (
    codePoints.length > 0 &&
    codePoints.length <= maximumCodePoints &&
    !isJavaWhitespace(codePoints[0]) &&
    !isJavaWhitespace(codePoints.at(-1))
  );
}

/** 展示名称拒绝控制/格式字符与非规范空白，只允许单个内部 ASCII 空格，不替用户重写原值。 */
export function isValidRecipientDisplayName(
  value: string,
  maximumCodePoints: number,
) {
  const codePoints = [...value];
  if (
    codePoints.length === 0 ||
    codePoints.length > maximumCodePoints ||
    CONTROL_OR_FORMAT_CHARACTER_PATTERN.test(value)
  ) {
    return false;
  }
  for (const [index, codePoint] of codePoints.entries()) {
    if (!isJavaWhitespace(codePoint)) continue;
    if (codePoint !== ' ') return false;
    const isBoundary = index === 0 || index === codePoints.length - 1;
    if (isBoundary || codePoints[index - 1] === ' ') return false;
  }
  return true;
}

function isJavaWhitespace(value: string | undefined) {
  return value !== undefined && JAVA_WHITESPACE_CHARACTERS.has(value);
}
