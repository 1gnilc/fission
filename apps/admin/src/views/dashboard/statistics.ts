import type { StatisticsApi } from '#/api/statistics';

import { toUtcInstant } from '@vben/utils';
import { DEFAULT_DECIMAL_PLACES } from '@vben/utils/decimal';

import dayjs from 'dayjs';
import timezonePlugin from 'dayjs/plugin/timezone.js';
import utc from 'dayjs/plugin/utc.js';

dayjs.extend(utc);
dayjs.extend(timezonePlugin);

/** 统计页面显示时区中的本地起止时间二元组，格式 YYYY-MM-DD HH:mm:ss，包含两端；提交前转成 UTC。 */
export type StatisticsDateTimeRange = [string, string];

export const STATISTICS_RANGE_PRESETS = [
  'TODAY',
  'YESTERDAY',
  'LAST_24_HOURS',
  'LAST_7_DAYS',
  'LAST_14_DAYS',
  'LAST_30_DAYS',
  'THIS_MONTH',
  'LAST_MONTH',
] as const;

/** 统计时间范围预设，包含自然日、最近时段和月份。 */
export type StatisticsRangePreset = (typeof STATISTICS_RANGE_PRESETS)[number];

const DATE_TIME_FORMAT = 'YYYY-MM-DD HH:mm:ss';
const MAX_RANGE_DAYS = {
  DAY: 90,
  HOUR: 7,
} satisfies Record<StatisticsApi.Granularity, number>;

export function createNgnFormatter(locale: string): Intl.NumberFormat {
  return new Intl.NumberFormat(locale, {
    currency: 'NGN',
    currencyDisplay: 'code',
    maximumFractionDigits: DEFAULT_DECIMAL_PLACES,
    minimumFractionDigits: DEFAULT_DECIMAL_PLACES,
    style: 'currency',
  });
}

export function isStatisticsAmount(
  value: string,
): value is StatisticsApi.Amount {
  return /^-?\d+(?:\.\d+)?$/.test(value);
}

export function createDefaultStatisticsRange(
  now: string,
  timezone: string,
): StatisticsDateTimeRange {
  return createStatisticsPresetRange('LAST_7_DAYS', now, timezone);
}

/** 自然日预设按显示时区划分；最近 24 小时按绝对时长计算，跨夏令时切换也保持 24 小时。 */
export function createStatisticsPresetRange(
  preset: StatisticsRangePreset,
  now: string,
  timezone: string,
): StatisticsDateTimeRange {
  const localNow = dayjs.utc(now).tz(timezone);
  const formatRange = (
    from: dayjs.Dayjs,
    to: dayjs.Dayjs,
  ): StatisticsDateTimeRange => [
    from.format(DATE_TIME_FORMAT),
    to.format(DATE_TIME_FORMAT),
  ];

  switch (preset) {
    case 'LAST_7_DAYS': {
      return formatRange(localNow.subtract(6, 'day').startOf('day'), localNow);
    }
    case 'LAST_14_DAYS': {
      return formatRange(localNow.subtract(13, 'day').startOf('day'), localNow);
    }
    case 'LAST_24_HOURS': {
      return formatRange(
        dayjs.utc(now).subtract(24, 'hour').tz(timezone),
        localNow,
      );
    }
    case 'LAST_30_DAYS': {
      return formatRange(localNow.subtract(29, 'day').startOf('day'), localNow);
    }
    case 'LAST_MONTH': {
      const lastMonth = localNow.subtract(1, 'month');
      return formatRange(lastMonth.startOf('month'), lastMonth.endOf('month'));
    }
    case 'THIS_MONTH': {
      return formatRange(localNow.startOf('month'), localNow);
    }
    case 'TODAY': {
      return formatRange(localNow.startOf('day'), localNow);
    }
    case 'YESTERDAY': {
      const yesterday = localNow.subtract(1, 'day');
      return formatRange(yesterday.startOf('day'), yesterday.endOf('day'));
    }
  }
}

export function formatStatisticsBucketLabel(
  bucketStart: string,
  granularity: StatisticsApi.Granularity,
  locale: string,
  timezone: string,
): string {
  const bucket = dayjs(bucketStart);
  if (!bucket.isValid()) return bucketStart;
  return new Intl.DateTimeFormat(
    locale,
    granularity === 'HOUR'
      ? {
          hour: '2-digit',
          hourCycle: 'h23',
          minute: '2-digit',
          timeZone: timezone,
        }
      : {
          day: '2-digit',
          month: '2-digit',
          timeZone: timezone,
          year: 'numeric',
        },
  ).format(bucket.toDate());
}

export function formatStatisticsDateRange(
  range: StatisticsDateTimeRange,
  locale: string,
): string {
  const formatter = new Intl.DateTimeFormat(locale, {
    day: '2-digit',
    month: '2-digit',
    timeZone: 'UTC',
    year: 'numeric',
  });
  return formatter.formatRange(
    dayjs.utc(range[0]).toDate(),
    dayjs.utc(range[1]).toDate(),
  );
}

export function createTodayStatisticsQuery(
  now: string,
  timezone: string,
): StatisticsApi.OverviewQuery {
  const localNow = dayjs.utc(now).tz(timezone);
  const from = toUtcInstant(
    localNow.startOf('day').format(DATE_TIME_FORMAT),
    timezone,
  );
  const to = toUtcInstant(localNow.format(DATE_TIME_FORMAT), timezone);
  if (!from || !to) throw new Error('Invalid statistics today range');
  return { from, to };
}

/** 在请求边界把显示时区中的本地时间转成 UTC；趋势仍携带该时区用于 Server 分桶。 */
export function createStatisticsRangeQuery(
  range: StatisticsDateTimeRange,
  granularity: StatisticsApi.Granularity,
  timezone: string,
): StatisticsApi.RangeQuery {
  const from = toUtcInstant(range[0], timezone);
  const to = toUtcInstant(range[1], timezone);
  if (!from || !to) throw new Error('Invalid statistics range');
  return { from, granularity, timezone, to };
}

export function isStatisticsRangeAllowed(
  range: null | StatisticsDateTimeRange,
  granularity: StatisticsApi.Granularity,
  timezone: string,
): range is StatisticsDateTimeRange {
  if (!range) return false;
  const from = dayjs.tz(range[0], timezone);
  const to = dayjs.tz(range[1], timezone);
  if (!from.isValid() || !to.isValid() || from.isAfter(to)) return false;
  if (granularity === 'DAY') {
    const wallFrom = dayjs.utc(range[0]);
    const wallTo = dayjs.utc(range[1]);
    return wallTo.diff(wallFrom) <= MAX_RANGE_DAYS.DAY * 24 * 60 * 60 * 1000;
  }
  return to.diff(from) <= MAX_RANGE_DAYS.HOUR * 24 * 60 * 60 * 1000;
}
