import { describe, expect, it } from 'vitest';
import { utils, write } from 'xlsx';

import {
  MAX_PAYMENT_BANK_IMPORT_ROWS,
  MAX_PAYMENT_BANK_WORKSHEET_ROWS,
  parsePaymentBankWorkbook,
  validatePaymentBankRows,
} from '../payment-bank/import';

describe('payment bank spreadsheet import', () => {
  it('filters fully blank rows and reports partially blank rows', () => {
    const result = validatePaymentBankRows([
      ['NGR044', 'Access Bank'],
      ['', ''],
      ['NGR058', ''],
      ['', 'First Bank'],
      ['NGR011', 'First   Bank'],
      [' NGR012 ', ' Boundary Bank '],
    ]);

    expect(result.banks).toEqual([
      { bankCode: 'NGR044', name: 'Access Bank' },
      { bankCode: 'NGR011', name: 'First   Bank' },
    ]);
    expect(result.blankRowCount).toBe(1);
    expect(result.invalidRows).toEqual([3, 4, 6]);
    expect(result.tooMany).toBe(false);
  });

  it('reads the first worksheet from an XLSX workbook', () => {
    const workbook = utils.book_new();
    utils.book_append_sheet(
      workbook,
      utils.aoa_to_sheet([
        ['Bank Code', 'Name'],
        ['NGR044', 'Access Bank'],
        ['NGR058', 'GTBank'],
      ]),
      'Banks',
    );

    const result = parsePaymentBankWorkbook(
      write(workbook, { bookType: 'xlsx', type: 'array' }),
    );

    expect(result.banks).toEqual([
      { bankCode: 'NGR044', name: 'Access Bank' },
      { bankCode: 'NGR058', name: 'GTBank' },
    ]);
    expect(result.invalidRows).toEqual([]);
  });

  it('decodes a CSV without a BOM as UTF-8', () => {
    const data = new TextEncoder().encode('NGR044,第一银行');

    const result = parsePaymentBankWorkbook(data.buffer, 'csv');

    expect(result.banks).toEqual([{ bankCode: 'NGR044', name: '第一银行' }]);
  });

  it('ignores columns beyond the two-column import contract', () => {
    const csv = [
      'NGR044',
      'Access Bank',
      ...Array.from({ length: 16_382 }, () => ''),
    ].join(',');

    const result = parsePaymentBankWorkbook(
      new TextEncoder().encode(csv).buffer,
      'csv',
    );

    expect(result.banks).toEqual([{ bankCode: 'NGR044', name: 'Access Bank' }]);
    expect(result.tooMany).toBe(false);
  });

  it('marks a workbook over the backend batch limit', () => {
    const rows = Array.from(
      { length: MAX_PAYMENT_BANK_IMPORT_ROWS + 1 },
      (_, index) => [`BANK-${index}`, `Bank ${index}`],
    );

    expect(validatePaymentBankRows(rows).tooMany).toBe(true);
  });

  it('stops a worksheet that exceeds the physical row safety limit', () => {
    const csv = Array.from(
      { length: MAX_PAYMENT_BANK_WORKSHEET_ROWS + 1 },
      (_, index) => `BANK-${index},Bank ${index}`,
    ).join('\n');

    const result = parsePaymentBankWorkbook(
      new TextEncoder().encode(csv).buffer,
      'csv',
    );

    expect(result.banks).toEqual([]);
    expect(result.tooMany).toBe(true);
  });
});
