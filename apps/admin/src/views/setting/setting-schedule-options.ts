import { computed } from 'vue';

import { SettingApi } from '#/api/setting';
import { $t } from '#/locales';

const weekdayMessageKeys = {
  FRIDAY: 'page.finance.weekdays.FRIDAY',
  MONDAY: 'page.finance.weekdays.MONDAY',
  SATURDAY: 'page.finance.weekdays.SATURDAY',
  SUNDAY: 'page.finance.weekdays.SUNDAY',
  THURSDAY: 'page.finance.weekdays.THURSDAY',
  TUESDAY: 'page.finance.weekdays.TUESDAY',
  WEDNESDAY: 'page.finance.weekdays.WEDNESDAY',
} as const satisfies Record<SettingApi.Weekday, string>;

export function useSettingScheduleOptions() {
  const weekdayOptions = computed(() =>
    SettingApi.Weekdays.map((value) => ({
      label: $t(weekdayMessageKeys[value]),
      value,
    })),
  );
  const supportedValuesOf = Reflect.get(Intl, 'supportedValuesOf') as
    | ((key: string) => string[])
    | undefined;
  const timeZoneOptions = (
    supportedValuesOf?.('timeZone') ?? ['Africa/Lagos']
  ).map((value) => ({ label: value, value }));

  return { timeZoneOptions, weekdayOptions };
}
