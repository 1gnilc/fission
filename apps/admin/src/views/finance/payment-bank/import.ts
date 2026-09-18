import type { PaymentBankApi } from '#/api/finance';

import { read, utils } from 'xlsx';

export const MAX_PAYMENT_BANK_IMPORT_ROWS = 1000;
export const MAX_PAYMENT_BANK_IMPORT_FILE_BYTES = 10 * 1024 * 1024;
export const MAX_PAYMENT_BANK_WORKSHEET_ROWS = 5000;

/** 银行导入文件的首表解析与校验结果。 */
export interface PaymentBankImportParseResult {
  /** 可提交的银行名称和所选服务商路由编码行。 */
  banks: PaymentBankApi.PaymentBankImport['banks'];
  /** 已忽略的空白行数量。 */
  blankRowCount: number;
  /** 非法行在原表中的行号，从 1 开始，包含表头占用位置。 */
  invalidRows: number[];
  /** 工作表行数或有效银行行数超过导入上限。 */
  tooMany: boolean;
}

const BANK_CODE_HEADERS = new Set([
  'bank code',
  'bankcode',
  'code',
  '銀行編碼',
  '银行编码',
]);
const BANK_NAME_HEADERS = new Set([
  'bank name',
  'name',
  '名称',
  '名稱',
  '銀行名稱',
  '银行名称',
]);

export function parsePaymentBankWorkbook(
  data: ArrayBuffer,
  format?: string,
): PaymentBankImportParseResult {
  // 仅读取首个工作表并多读一行，避免异常文件在前端无限展开。
  const readOptions = {
    sheetRows: MAX_PAYMENT_BANK_WORKSHEET_ROWS + 1,
    sheets: 0,
  };
  const workbook =
    format === 'csv'
      ? read(new TextDecoder('utf-8', { fatal: true }).decode(data), {
          ...readOptions,
          type: 'string',
        })
      : read(data, readOptions);
  const firstSheetName = workbook.SheetNames[0];
  if (!firstSheetName) throw new Error('Payment Bank workbook has no sheet');
  const worksheet = workbook.Sheets[firstSheetName];
  if (!worksheet) throw new Error('Payment Bank workbook sheet is missing');
  const worksheetReference = worksheet['!fullref'] ?? worksheet['!ref'];
  if (!worksheetReference) return validatePaymentBankRows([]);
  const worksheetRange = utils.decode_range(worksheetReference);
  if (worksheetRange.e.r + 1 > MAX_PAYMENT_BANK_WORKSHEET_ROWS) {
    return {
      banks: [],
      blankRowCount: 0,
      invalidRows: [],
      tooMany: true,
    };
  }
  const rows = utils.sheet_to_json<unknown[]>(worksheet, {
    blankrows: true,
    defval: '',
    header: 1,
    // 导入合同只读取 A、B 两列，避免超宽工作表造成无意义的单元格遍历。
    range: {
      e: { c: 1, r: worksheetRange.e.r },
      s: { c: 0, r: 0 },
    },
    raw: false,
  });
  return validatePaymentBankRows(rows);
}

/** 仅校验导入列并保留原始行号；银行编码和名称不自动 trim，异常行留给用户修正而非悄悄改写。 */
export function validatePaymentBankRows(
  rows: unknown[][],
): PaymentBankImportParseResult {
  const banks: PaymentBankApi.PaymentBankImport['banks'] = [];
  const invalidRows: number[] = [];
  let blankRowCount = 0;
  const headerIndex = rows.findIndex((row) => !isBlankRow(row));
  const hasHeader =
    headerIndex !== -1 && isSupportedHeaderRow(rows[headerIndex] ?? []);

  rows.forEach((row, index) => {
    if (hasHeader && index === headerIndex) return;
    const bankCode = readCell(row[0]);
    const name = readCell(row[1]);
    if (!bankCode && !name) {
      blankRowCount++;
      return;
    }
    if (!isValidCellValue(bankCode) || !isValidCellValue(name)) {
      invalidRows.push(index + 1);
      return;
    }
    banks.push({ bankCode, name });
  });

  return {
    banks,
    blankRowCount,
    invalidRows,
    tooMany: banks.length > MAX_PAYMENT_BANK_IMPORT_ROWS,
  };
}

function isBlankRow(row: unknown[]) {
  return !readCell(row[0]) && !readCell(row[1]);
}

function isSupportedHeaderRow(row: unknown[]) {
  return (
    BANK_CODE_HEADERS.has(readCell(row[0]).trim().toLocaleLowerCase()) &&
    BANK_NAME_HEADERS.has(readCell(row[1]).trim().toLocaleLowerCase())
  );
}

function readCell(value: unknown) {
  if (typeof value === 'string') return value;
  if (typeof value === 'number' || typeof value === 'boolean') {
    return String(value);
  }
  return '';
}

function isValidCellValue(value: string) {
  return Boolean(value) && value === value.trim();
}
