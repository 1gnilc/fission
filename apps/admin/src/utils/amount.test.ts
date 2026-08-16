import { describe, expect, it } from 'vitest';

import {
  canonicalizeAmount,
  NON_NEGATIVE_AMOUNT_PATTERN,
  POSITIVE_AMOUNT_PATTERN,
} from './amount';

describe('amount validation', () => {
  it('accepts no more than two effective decimal places', () => {
    expect(NON_NEGATIVE_AMOUNT_PATTERN.test('12')).toBe(true);
    expect(NON_NEGATIVE_AMOUNT_PATTERN.test('12.1')).toBe(true);
    expect(NON_NEGATIVE_AMOUNT_PATTERN.test('12.12')).toBe(true);
    expect(NON_NEGATIVE_AMOUNT_PATTERN.test('12.12000')).toBe(true);
    expect(NON_NEGATIVE_AMOUNT_PATTERN.test('12.12100')).toBe(false);
  });

  it('keeps the positive rule separate from the decimal precision rule', () => {
    expect(POSITIVE_AMOUNT_PATTERN.test('0.00000')).toBe(false);
    expect(POSITIVE_AMOUNT_PATTERN.test('0.01000')).toBe(true);
  });

  it('canonicalizes accepted amounts to two decimal places', () => {
    expect(canonicalizeAmount('12')).toBe('12.00');
    expect(canonicalizeAmount('12.12000')).toBe('12.12');
    expect(canonicalizeAmount('12.12100')).toBeUndefined();
  });
});
