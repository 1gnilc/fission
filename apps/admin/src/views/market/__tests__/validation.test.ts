import { describe, expect, it } from 'vitest';

import { isValidCategoryCode, isValidMarketName } from '../validation';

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
    expect(isValidCategoryCode('device')).toBe(true);
    expect(isValidCategoryCode('Device_10')).toBe(true);
    expect(isValidCategoryCode('_SOLAR')).toBe(false);
    expect(isValidCategoryCode('device-code')).toBe(false);
    expect(isValidCategoryCode(`A${'1'.repeat(64)}`)).toBe(false);
  });
});
