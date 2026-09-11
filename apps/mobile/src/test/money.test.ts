import { describe, expect, it } from 'vitest';

import { formatNairaString, formatWholeNairaString } from '#/utils/money';

describe('currency presentation', () => {
  it('preserves cents beyond safe integer capacity and locale grouping', () => {
    expect(formatNairaString('99999999999999999.99', 'en-NG')).toBe(
      '₦99,999,999,999,999,999.99',
    );
    expect(formatNairaString('1234.50', 'de-DE')).toBe('1.234,50\u00A0₦');
  });

  it('shows whole withdrawals without rounding', () => {
    expect(formatWholeNairaString('1000.00', 'en-NG')).toBe('₦1,000');
    expect(() => formatWholeNairaString('1000.01', 'en-NG')).toThrow(Error);
  });

  it('does not disguise invalid or sub-cent amounts as zero', () => {
    expect(() => formatNairaString('invalid', 'en-NG')).toThrow(
      /Invalid argument/u,
    );
    expect(() => formatNairaString('0.0049', 'en-NG')).toThrow(
      /fit the requested decimal places/u,
    );
  });
});
