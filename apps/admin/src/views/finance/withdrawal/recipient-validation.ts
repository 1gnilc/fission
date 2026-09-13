// Keep recipient validation aligned with the Server's ClientBusinessStringRules.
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
