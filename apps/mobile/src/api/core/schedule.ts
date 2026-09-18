/** 工作或提现日历使用的星期协议值，按各自配置时区解释。 */
export const Weekdays = [
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
  'SUNDAY',
] as const;

/** 服务端星期标识，用于工作及提现配置；实际日期按各自配置的时区判断。 */
export type Weekday = (typeof Weekdays)[number];
