import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { describe, expect, it } from 'vitest';

import { FinanceApi } from '#/api';

const SUPPAY_BANK_TABLE_PATH = resolve(
  process.cwd(),
  'docs/channel/suppay/五、（尼日利亚）银行编码表.md',
);
const SUPPAY_BANK_IMPORT_PATH = resolve(
  process.cwd(),
  'docs/channel/suppay/五、（尼日利亚）银行编码表导入.json',
);

function readSuppayBankTable() {
  const markdown = readFileSync(SUPPAY_BANK_TABLE_PATH, 'utf8');
  return [...markdown.matchAll(/^\|\s*(\d+)\s*\|\s*([^|]+?)\s*\|$/gmu)].map(
    ([, bankCode, name]) => ({ bankCode, name }),
  );
}

function isPaymentBankImportArtifact(
  value: unknown,
): value is FinanceApi.PaymentBankImport {
  if (!value || typeof value !== 'object') return false;
  if (!('banks' in value) || !Array.isArray(value.banks)) return false;
  if (
    !('provider' in value) ||
    typeof value.provider !== 'string' ||
    !FinanceApi.PaymentProviders.some((provider) => provider === value.provider)
  ) {
    return false;
  }
  return value.banks.every(
    (bank) =>
      bank &&
      typeof bank === 'object' &&
      'bankCode' in bank &&
      typeof bank.bankCode === 'string' &&
      'name' in bank &&
      typeof bank.name === 'string',
  );
}

describe('suppay payment bank import artifact', () => {
  it('matches the complete Suppay bank table and Admin atomic-import contract', () => {
    const parsed: unknown = JSON.parse(
      readFileSync(SUPPAY_BANK_IMPORT_PATH, 'utf8'),
    );
    expect(isPaymentBankImportArtifact(parsed)).toBe(true);
    if (!isPaymentBankImportArtifact(parsed)) {
      throw new Error('Suppay Payment Bank import artifact is invalid');
    }
    const artifact = parsed;

    expect(Object.keys(artifact).toSorted()).toEqual(['banks', 'provider']);
    expect(artifact.provider).toBe('suppay');
    expect(artifact.banks).toEqual(readSuppayBankTable());
    expect(artifact.banks).toHaveLength(61);
    expect(new Set(artifact.banks.map(({ bankCode }) => bankCode)).size).toBe(
      61,
    );
    expect(
      artifact.banks.every(
        (bank) =>
          Object.keys(bank).toSorted().join(',') === 'bankCode,name' &&
          bank.bankCode.length > 0 &&
          bank.name.length > 0,
      ),
    ).toBe(true);
  });
});
