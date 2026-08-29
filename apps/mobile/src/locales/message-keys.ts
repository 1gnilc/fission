import type { Weekday } from '#/api/core';

const weekdayMessageKeys = {
  FRIDAY: 'weekdays.FRIDAY',
  MONDAY: 'weekdays.MONDAY',
  SATURDAY: 'weekdays.SATURDAY',
  SUNDAY: 'weekdays.SUNDAY',
  THURSDAY: 'weekdays.THURSDAY',
  TUESDAY: 'weekdays.TUESDAY',
  WEDNESDAY: 'weekdays.WEDNESDAY',
} as const satisfies Record<Weekday, string>;

export { weekdayMessageKeys };
