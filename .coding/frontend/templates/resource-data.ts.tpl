import type { FormSchema, GridColumn } from '@/ui';
import type { __RESOURCE_API_NAMESPACE__ } from '@/api';

import { t } from '@/locales';

interface __RESOURCE_NAME__Filters {
  name?: string;
  status?: __RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__['status'];
}

export function useGridFormSchema(): Array<
  FormSchema<__RESOURCE_NAME__Filters>
> {
  return [
    {
      component: 'Input',
      fieldName: 'name',
      label: t('__MESSAGE_PREFIX__.filters.name'),
    },
    {
      component: 'Select',
      fieldName: 'status',
      label: t('__MESSAGE_PREFIX__.filters.status'),
    },
  ];
}

export function useColumns(): Array<
  GridColumn<__RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__>
> {
  return [
    {
      field: 'name',
      minWidth: 180,
      title: t('__MESSAGE_PREFIX__.table.name'),
    },
    {
      field: 'status',
      slots: { default: 'status' },
      title: t('__MESSAGE_PREFIX__.table.status'),
      width: 120,
    },
    {
      field: 'createTime',
      title: t('__MESSAGE_PREFIX__.table.createTime'),
      width: 180,
    },
    {
      field: 'operation',
      slots: { default: 'action' },
      title: t('common.actions'),
      width: 160,
    },
  ];
}
