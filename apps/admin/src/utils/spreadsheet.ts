import type { CellObject } from 'xlsx';

import type { PageResult } from '#/api';

export interface SpreadsheetColumn<Row> {
  exportValue: (row: Row) => number | string;
  title: string;
}

interface SpreadsheetPresentation<Row> {
  columns: readonly SpreadsheetColumn<Row>[];
  sheetName: string;
}

const pageSize = 200;

export async function createPaginatedSpreadsheet<Row>(
  fetchPage: (page: {
    currentPage: number;
    pageSize: number;
  }) => Promise<PageResult<Row>>,
  { columns, sheetName }: SpreadsheetPresentation<Row>,
): Promise<Blob> {
  const firstPage = await fetchPage({ currentPage: 1, pageSize });
  const rows = [...firstPage.list];
  for (let currentPage = 2; currentPage <= firstPage.totalPage; currentPage++) {
    const page = await fetchPage({ currentPage, pageSize });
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
