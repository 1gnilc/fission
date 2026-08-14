import { describe, expect, it } from 'vitest';

import { formatNairaString } from '#/utils/money';

describe('formatNairaString', () => {
  it('groups canonical decimal strings without floating point conversion', () => {
    expect(formatNairaString('1000.00', 'en-US')).toBe('₦1,000.00');
    expect(formatNairaString('12345678901234567890.10', 'en-US')).toBe(
      '₦12,345,678,901,234,567,890.10',
    );
  });

  it('normalizes a missing fractional part to two decimal places', () => {
    expect(formatNairaString('0', 'en-US')).toBe('₦0.00');
    expect(formatNairaString('12.5', 'en-US')).toBe('₦12.50');
  });
});
