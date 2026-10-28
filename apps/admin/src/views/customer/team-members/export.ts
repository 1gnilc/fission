import type { CellObject } from 'xlsx';

import type { CustomerApi } from '#/api';

import { getCustomerDescendantPage } from '#/api';

export interface CustomerDescendantExportColumn {
  exportValue: (row: CustomerApi.Descendant) => number | string;
  field: keyof CustomerApi.Descendant;
  title: string;
}

interface SpreadsheetPresentation {
  columns: readonly CustomerDescendantExportColumn[];
  sheetName: string;
}

export async function createCustomerDescendantsSpreadsheet(
  customerId: string,
  { columns, sheetName }: SpreadsheetPresentation,
): Promise<Blob> {
  const firstPage = await getCustomerDescendantPage({
    currentPage: 1,
    customerId,
    pageSize: 200,
  });
  const totalPage = firstPage.totalPage;
  const rows = [...firstPage.list];
  for (let currentPage = 2; currentPage <= totalPage; currentPage++) {
    const page = await getCustomerDescendantPage({
      currentPage,
      customerId,
      pageSize: 200,
    });
    rows.push(...page.list);
  }

  const { utils, write } = await import('xlsx');
  const values = [
    columns.map(({ title }) => title),
    ...rows.map((row) => columns.map(({ exportValue }) => exportValue(row))),
  ];
  const cells: CellObject[][] = values.map((row) =>
    row.map((value) =>
      typeof value === 'number' ? { t: 'n', v: value } : { t: 's', v: value },
    ),
  );
  const worksheet = utils.aoa_to_sheet(cells);
  worksheet['!cols'] = columns.map((_, index) => {
    let width = 12;
    for (const row of values) {
      width = Math.max(width, String(row[index]).length + 2);
    }
    return { wch: Math.min(50, width) };
  });
  const workbook = utils.book_new();
  utils.book_append_sheet(workbook, worksheet, sheetName);
  const content: ArrayBuffer = write(workbook, {
    bookType: 'xlsx',
    type: 'array',
  });
  return new Blob([content], {
    type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
  });
}
