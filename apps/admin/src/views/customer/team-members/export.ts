import type { CustomerApi } from '#/api';
import type { SpreadsheetColumn } from '#/utils/spreadsheet';

import { getCustomerDescendantPage } from '#/api';
import { createPaginatedSpreadsheet } from '#/utils/spreadsheet';

export interface CustomerDescendantExportColumn extends SpreadsheetColumn<CustomerApi.Descendant> {
  field: keyof CustomerApi.Descendant;
}

interface SpreadsheetPresentation {
  columns: readonly CustomerDescendantExportColumn[];
  sheetName: string;
}

export function createCustomerDescendantsSpreadsheet(
  customerId: string,
  presentation: SpreadsheetPresentation,
): Promise<Blob> {
  return createPaginatedSpreadsheet(
    (page) => getCustomerDescendantPage({ ...page, customerId }),
    presentation,
  );
}
