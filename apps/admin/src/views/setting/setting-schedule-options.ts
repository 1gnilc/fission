import { computed } from 'vue';

import { SettingApi } from '#/api/setting';
import { $t } from '#/locales';

const weekdayMessageKeys = {
  FRIDAY: 'finance.weekdays.FRIDAY',
  MONDAY: 'finance.weekdays.MONDAY',
  SATURDAY: 'finance.weekdays.SATURDAY',
  SUNDAY: 'finance.weekdays.SUNDAY',
  THURSDAY: 'finance.weekdays.THURSDAY',
  TUESDAY: 'finance.weekdays.TUESDAY',
  WEDNESDAY: 'finance.weekdays.WEDNESDAY',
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
