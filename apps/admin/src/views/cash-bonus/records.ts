import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { PageParams, PageResult } from '#/api';
import type { SpreadsheetColumn } from '#/utils/spreadsheet';

import { computed, onBeforeUnmount, ref, shallowRef } from 'vue';

import {
  downloadFileFromBlob,
  formatDate,
  getCurrentTimezone,
  trimToNull,
} from '@vben/utils';

import { ElMessage, ElMessageBox } from 'element-plus';

import { $t } from '#/locales';
import { createPaginatedSpreadsheet } from '#/utils/spreadsheet';

import { formatCashBonusCount } from './presentation';

export type CashBonusColumn<Row> = NonNullable<
  VxeTableGridColumns<Row>
>[number] &
  SpreadsheetColumn<Row>;

export function toGridColumns<Row>(
  columns: CashBonusColumn<Row>[],
): NonNullable<VxeTableGridColumns<Row>> {
  return columns.map(({ exportValue, ...column }) => ({
    formatter: ({ row }) => exportValue(row),
    ...column,
  }));
}

export function customerSearchFields(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'customerId',
      label: $t('cash-bonus.fields.customerId'),
      componentProps: { inputmode: 'numeric' },
    },
    {
      component: 'Input',
      fieldName: 'phone',
      label: $t('cash-bonus.fields.phone'),
      componentProps: { inputmode: 'tel' },
    },
  ];
}

export function normalizeCustomerFilters(fields: {
  customerId?: string;
  phone?: string;
}) {
  const { customerId, phone } = trimToNull({
    customerId: fields.customerId,
    phone: fields.phone,
  });
  return { customerId: customerId ?? undefined, phone: phone ?? undefined };
}

export function dateRangeField(
  fieldName: string,
  label: string,
): VbenFormSchema {
  return {
    component: 'DateTimeRange',
    componentProps: {
      clearable: true,
      endPlaceholder: $t('page.finance.fields.rangeEnd'),
      startPlaceholder: $t('page.finance.fields.rangeStart'),
    },
    fieldName,
    label,
  };
}

export function useCashBonusRecords<Row, Filters extends PageParams>(
  loadPage: (query: Filters & PageParams) => Promise<PageResult<Row>>,
  loadExportPage: (query: Filters & PageParams) => Promise<PageResult<Row>>,
) {
  const applied = shallowRef<{
    filters: Filters;
    firstRow?: Row;
    total: number;
  }>();
  const loadFailed = ref(false);
  const exporting = ref(false);
  let active = true;
  onBeforeUnmount(() => {
    active = false;
  });

  async function query(
    filters: Filters,
    { currentPage, pageSize }: PageParams,
  ) {
    loadFailed.value = false;
    applied.value = undefined;
    try {
      const result = await loadPage({ ...filters, currentPage, pageSize });
      applied.value = {
        filters,
        firstRow: result.list[0],
        total: result.totalCount,
      };
      return { list: result.list, total: result.totalCount };
    } catch {
      loadFailed.value = true;
      return { list: [], total: 0 };
    }
  }

  async function exportMatches(title: string, columns: CashBonusColumn<Row>[]) {
    const snapshot = applied.value;
    if (!snapshot?.total || exporting.value) return;
    exporting.value = true;
    try {
      const confirmed = await ElMessageBox.confirm(
        $t('cash-bonus.export.description', {
          count: formatCashBonusCount(snapshot.total),
        }),
        $t('cash-bonus.export.title', { title }),
        {
          cancelButtonText: $t('common.cancel'),
          confirmButtonText: $t('cash-bonus.export.button'),
        },
      ).then(
        () => true,
        () => false,
      );
      if (!confirmed || !active) return;
      const source = await createPaginatedSpreadsheet(
        (page) => loadExportPage({ ...snapshot.filters, ...page }),
        { columns, sheetName: title.slice(0, 31) },
      );
      const timestamp = formatDate(
        new Date(),
        'YYYY-MM-DD_HHmmss',
        getCurrentTimezone(),
      );
      if (active)
        downloadFileFromBlob({
          source,
          fileName: `${title}_${timestamp}.xlsx`,
        });
    } catch {
      if (active) ElMessage.error($t('cash-bonus.export.failed'));
    } finally {
      exporting.value = false;
    }
  }

  return {
    canExport: computed(() => !!applied.value?.total),
    exporting,
    exportMatches,
    firstRow: computed(() => applied.value?.firstRow),
    hasFilters: computed(
      () =>
        applied.value &&
        Object.values(applied.value.filters).some(
          (value) => value !== undefined,
        ),
    ),
    loadFailed,
    query,
  };
}
