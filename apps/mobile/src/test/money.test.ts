import { describe, expect, it } from 'vitest';

import {
  addMoneyStrings,
  compareMoneyStrings,
  formatNairaString,
  formatWholeNairaString,
  multiplyMoneyByPercentage,
  multiplyMoneyByPercentageToWholeUnits,
  parseNairaMinorUnits,
  subtractMoneyStrings,
  subtractWholeMoneyStrings,
} from '#/utils/money';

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
    expect(formatNairaString('12.12000', 'en-US')).toBe('₦12.12');
    expect(formatNairaString('12.123456', 'en-US')).toBe('₦12.123456');
  });
});

describe('whole-unit money', () => {
  it('accepts zero fractions and formats without decimals', () => {
    expect(formatWholeNairaString('1000', 'en-US')).toBe('₦1,000');
    expect(formatWholeNairaString('1000.00', 'en-US')).toBe('₦1,000');
    expect(() => formatWholeNairaString('1000.01', 'en-US')).toThrow(
      'Money must use whole units.',
    );
  });

  it('rounds Withdrawal fees before subtracting them', () => {
    expect(multiplyMoneyByPercentageToWholeUnits('30001', '1.00')).toBe('300');
    expect(multiplyMoneyByPercentageToWholeUnits('1000', '30.05')).toBe('301');
    expect(() =>
      multiplyMoneyByPercentageToWholeUnits('1000.01', '1.00'),
    ).toThrow('Money must use whole units.');
    expect(subtractWholeMoneyStrings('1000.00', '300')).toBe('700');
  });
});

describe('money arithmetic', () => {
  it('accepts trailing zeros beyond two decimal places', () => {
    expect(parseNairaMinorUnits('12.12000')).toBe(1212n);
    expect(parseNairaMinorUnits('12.12100')).toBeUndefined();
  });

  it('keeps canonical two-decimal calculations out of floating point', () => {
    expect(addMoneyStrings('3000.00', '200.50')).toBe('3200.50');
    expect(addMoneyStrings('1.123456', '2.000001')).toBe('3.123457');
    expect(subtractMoneyStrings('1000.00', '2.50')).toBe('997.50');
    expect(multiplyMoneyByPercentage('1000.00', '0.25')).toBe('2.50');
    expect(multiplyMoneyByPercentage('1.00', '0.50')).toBe('0.01');
    expect(compareMoneyStrings('999.99', '1000.00')).toBeLessThan(0);
  });
});
