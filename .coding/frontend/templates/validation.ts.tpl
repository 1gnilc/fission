export function normalizeOptionalText(value: string): null | string {
  const normalized = value.trim();
  return normalized ? normalized : null;
}

export function hasAtMostCodePoints(value: string, maximum: number) {
  return Array.from(value).length <= maximum;
}
