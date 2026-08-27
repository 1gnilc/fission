import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { describe, expect, it } from 'vitest';

import { parsePaymentBankWorkbook } from '../payment-bank/import';

const SHPAY_BANK_WORKBOOK_PATH = resolve(
  process.cwd(),
  'docs/channel/shpay/七、尼日利亚银行编码表.xlsx',
);
const SHPAY_BANK_DOCUMENT_PATH = resolve(
  process.cwd(),
  'docs/channel/shpay/七、尼日利亚银行编码表.json',
);

interface ShPayBankDocument {
  result: { bankCode: string; bankName: string }[];
  success: true;
}

function isShPayBankDocument(value: unknown): value is ShPayBankDocument {
  if (!value || typeof value !== 'object') return false;
  if (!('success' in value) || value.success !== true) return false;
  if (!('result' in value) || !Array.isArray(value.result)) return false;
  return value.result.every(
    (bank) =>
      bank &&
      typeof bank === 'object' &&
      'bankCode' in bank &&
      typeof bank.bankCode === 'string' &&
      'bankName' in bank &&
      typeof bank.bankName === 'string',
  );
}

describe('shpay payment bank workbook', () => {
  it('matches the complete Provider document and Admin import contract', () => {
    const bytes = readFileSync(SHPAY_BANK_WORKBOOK_PATH);
    const workbook = Uint8Array.from(bytes).buffer;
    const parsed = parsePaymentBankWorkbook(workbook, 'xlsx');
    const providerDocument: unknown = JSON.parse(
      readFileSync(SHPAY_BANK_DOCUMENT_PATH, 'utf8'),
    );
    expect(isShPayBankDocument(providerDocument)).toBe(true);
    if (!isShPayBankDocument(providerDocument)) {
      throw new Error('SHPay bank document is invalid');
    }

    expect(parsed.invalidRows).toEqual([]);
    expect(parsed.tooMany).toBe(false);
    expect(parsed.banks).toEqual(
      providerDocument.result.map(({ bankCode, bankName }) => ({
        bankCode,
        name: bankName,
      })),
    );
    expect(parsed.banks).toHaveLength(211);
    expect(new Set(parsed.banks.map(({ bankCode }) => bankCode)).size).toBe(
      211,
    );
  });
});
