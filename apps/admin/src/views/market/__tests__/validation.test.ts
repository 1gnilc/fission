import { describe, expect, it } from 'vitest';

import {
  isValidCategoryCode,
  isValidDailyEarningRate,
  isValidMarketName,
  isValidProductAmount,
} from '../validation';

describe('market validation', () => {
  it('counts Product and category names by Unicode code point', () => {
    expect(isValidMarketName('Solar Product')).toBe(true);
    expect(isValidMarketName('\uD83D\uDE80'.repeat(100))).toBe(true);
    expect(isValidMarketName('\uD83D\uDE80'.repeat(101))).toBe(false);
    expect(isValidMarketName(' Solar')).toBe(false);
    expect(isValidMarketName('Solar ')).toBe(false);
    expect(isValidMarketName('Solar\nProduct')).toBe(false);
  });

  it('requires the canonical Product Category Code format', () => {
    expect(isValidCategoryCode('SOLAR_10')).toBe(true);
    expect(isValidCategoryCode('solar')).toBe(false);
    expect(isValidCategoryCode('_SOLAR')).toBe(false);
    expect(isValidCategoryCode(`A${'1'.repeat(64)}`)).toBe(false);
  });

  it('validates exact Product amount and Daily Earning Rate ranges', () => {
    expect(isValidProductAmount('0.01')).toBe(true);
    expect(isValidProductAmount('9999999999.99')).toBe(true);
    expect(isValidProductAmount('0.00')).toBe(false);
    expect(isValidProductAmount('1.001')).toBe(false);
    expect(isValidDailyEarningRate('0.01')).toBe(true);
    expect(isValidDailyEarningRate('100.00')).toBe(true);
    expect(isValidDailyEarningRate('100.01')).toBe(false);
  });
});
