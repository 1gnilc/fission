import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { LotteryApi } from '#/api';

import { LotteryApi as Lottery } from '#/api';
import { $t } from '#/locales';

import {
  lotteryActivityMessageKeys,
  lotteryProgressMessageKeys,
} from './message-keys';

export function useSearchSchema(): VbenFormSchema[] {
  return [
    { component: 'Input', fieldName: 'code', label: $t('page.lottery.code') },
    {
      component: 'Select',
      fieldName: 'progressStatus',
      label: $t('page.lottery.progress'),
      componentProps: {
        clearable: true,
        options: Lottery.ProgressStatuses.map((value) => ({
          value,
          label: $t(lotteryProgressMessageKeys[value]),
        })),
      },
    },
    {
      component: 'Select',
      fieldName: 'activityStatus',
      label: $t('page.lottery.activity'),
      componentProps: {
        clearable: true,
        options: Lottery.ActivityStatuses.map((value) => ({
          value,
          label: $t(lotteryActivityMessageKeys[value]),
        })),
      },
    },
  ];
}

export function useColumns(
  onActivityChange: (
    status: LotteryApi.ActivityStatus,
    row: LotteryApi.Round,
  ) => Promise<boolean>,
  canChangeActivity: (status: unknown, row: LotteryApi.Round) => boolean,
): VxeTableGridColumns<LotteryApi.Round> {
  return [
    { field: 'code', title: $t('page.lottery.code'), minWidth: 190 },
    {
      field: 'startTime',
      title: $t('page.lottery.startTime'),
      formatter: 'formatDateTime',
      width: 185,
    },
    {
      field: 'drawTime',
      title: $t('page.lottery.drawTime'),
      formatter: 'formatDateTime',
      width: 185,
    },
    {
      field: 'progressStatus',
      title: $t('page.lottery.progress'),
      slots: { default: 'progress' },
      width: 150,
    },
    {
      field: 'activityStatus',
      title: $t('page.lottery.activity'),
      align: 'center',
      cellRender: {
        name: 'CellSwitch',
        attrs: { beforeChange: onActivityChange, canChange: canChangeActivity },
        props: {
          activeValue: 'ENABLED',
          inactiveValue: 'DISABLED',
          'aria-label': $t('page.lottery.activity'),
        },
      },
      width: 110,
    },
    {
      field: 'virtualEntryCount',
      title: $t('page.lottery.virtualEntryCount'),
      width: 170,
    },
    {
      field: 'operation',
      title: $t('page.rbacCommon.actions'),
      slots: { default: 'actions' },
      fixed: 'right',
      width: 260,
    },
  ];
}
