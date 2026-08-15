export function formatViewCount(viewCount: string, locale: string) {
  try {
    return new Intl.NumberFormat(locale).format(BigInt(viewCount));
  } catch {
    return viewCount;
  }
}

export function getBusinessCode(error: unknown) {
  if (typeof error !== 'object' || error === null) return undefined;
  const response = Reflect.get(error, 'response');
  if (typeof response !== 'object' || response === null) return undefined;
  const data = Reflect.get(response, 'data');
  if (typeof data !== 'object' || data === null) return undefined;
  const code = Reflect.get(data, 'code');
  return typeof code === 'number' ? code : undefined;
}
