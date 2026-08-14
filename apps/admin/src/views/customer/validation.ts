const UPPERCASE = /\p{Lu}/u;
const LOWERCASE = /\p{Ll}/u;
const DIGIT = /\p{Nd}/u;
const SPECIAL = /[^\p{L}\p{N}\s]/u;
const WHITESPACE = /\s/u;

export function isValidCustomerPassword(value: string) {
  const length = [...value].length;
  if (length < 8 || length > 64 || WHITESPACE.test(value)) return false;

  const categories = [UPPERCASE, LOWERCASE, DIGIT, SPECIAL].filter((pattern) =>
    pattern.test(value),
  ).length;
  return categories >= 3;
}
