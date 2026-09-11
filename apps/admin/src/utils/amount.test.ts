import { describe, expect, it } from 'vitest';

import { AMOUNT_INPUT_PATTERN } from './amount';

describe('amount input grammar', () => {
  it('preserves plain text and integer capacity independently of fractional precision', () => {
    for (const value of ['0', '12.1200', '100.123456', '99999999999999999.99'])
      expect(AMOUNT_INPUT_PATTERN.test(value)).toBe(true);
    for (const value of [
      '',
      ' 1',
      '1 ',
      '1e2',
      '+1',
      '-1',
      '01',
      '100000000000000000',
    ])
      expect(AMOUNT_INPUT_PATTERN.test(value)).toBe(false);
  });
});
