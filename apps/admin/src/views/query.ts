import { toUtcInstant } from '@vben/utils';

interface UtcRange {
  from?: string;
  to?: string;
}

export function toUtcRange(value: unknown): UtcRange {
  if (!Array.isArray(value)) return {};
  const [from, to] = value;
  return {
    from: typeof from === 'string' ? toUtcInstant(from) : undefined,
    to: typeof to === 'string' ? toUtcInstant(to) : undefined,
  };
}
