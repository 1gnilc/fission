import { describe, expect, it } from 'vitest';

import {
  createDefaultStatisticsRange,
  createNgnFormatter,
  createStatisticsPresetRange,
  createStatisticsRangeQuery,
  createTodayStatisticsQuery,
  formatStatisticsBucketLabel,
  formatStatisticsDateRange,
  isStatisticsAmount,
  isStatisticsRangeAllowed,
} from '../statistics-data';

describe('statistics time range contracts', () => {
  it('formats NGN amounts with locale grouping without losing decimal precision', () => {
    expect(
      createNgnFormatter('en-US').format('12345678901234567.123456'),
    ).toContain('12,345,678,901,234,567.123456');
    expect(isStatisticsAmount('123.456')).toBe(true);
    expect(isStatisticsAmount('not-an-amount')).toBe(false);
  });

  it('defaults to the last seven local natural dates including today', () => {
    expect(
      createDefaultStatisticsRange('2026-08-28T03:47:19.000Z', 'Africa/Lagos'),
    ).toEqual(['2026-08-22 00:00:00', '2026-08-28 04:47:19']);
  });

  it('creates the supported preset ranges in the display timezone', () => {
    const now = '2026-08-28T03:47:19.000Z';
    const timezone = 'Africa/Lagos';

    expect(createStatisticsPresetRange('TODAY', now, timezone)).toEqual([
      '2026-08-28 00:00:00',
      '2026-08-28 04:47:19',
    ]);
    expect(createStatisticsPresetRange('YESTERDAY', now, timezone)).toEqual([
      '2026-08-27 00:00:00',
      '2026-08-27 23:59:59',
    ]);
    expect(createStatisticsPresetRange('LAST_24_HOURS', now, timezone)).toEqual(
      ['2026-08-27 04:47:19', '2026-08-28 04:47:19'],
    );
    expect(createStatisticsPresetRange('LAST_7_DAYS', now, timezone)).toEqual([
      '2026-08-22 00:00:00',
      '2026-08-28 04:47:19',
    ]);
    expect(createStatisticsPresetRange('LAST_14_DAYS', now, timezone)).toEqual([
      '2026-08-15 00:00:00',
      '2026-08-28 04:47:19',
    ]);
    expect(createStatisticsPresetRange('LAST_30_DAYS', now, timezone)).toEqual([
      '2026-07-30 00:00:00',
      '2026-08-28 04:47:19',
    ]);
    expect(createStatisticsPresetRange('THIS_MONTH', now, timezone)).toEqual([
      '2026-08-01 00:00:00',
      '2026-08-28 04:47:19',
    ]);
    expect(createStatisticsPresetRange('LAST_MONTH', now, timezone)).toEqual([
      '2026-07-01 00:00:00',
      '2026-07-31 23:59:59',
    ]);
  });

  it('keeps the last 24 hours absolute across daylight-saving changes', () => {
    expect(
      createStatisticsPresetRange(
        'LAST_24_HOURS',
        '2026-03-09T05:30:00.000Z',
        'America/New_York',
      ),
    ).toEqual(['2026-03-08 00:30:00', '2026-03-09 01:30:00']);
  });

  it('formats trend buckets according to granularity in the display timezone', () => {
    const bucketStart = '2026-08-27T23:00:00.000Z';

    expect(
      formatStatisticsBucketLabel(bucketStart, 'HOUR', 'en-GB', 'Africa/Lagos'),
    ).toBe('00:00');
    expect(
      formatStatisticsBucketLabel(bucketStart, 'DAY', 'en-GB', 'Africa/Lagos'),
    ).toBe('28/08/2026');
    expect(
      formatStatisticsDateRange(
        ['2026-08-27 01:00:00', '2026-08-28 02:00:00'],
        'en-GB',
      ),
    ).toContain('27/08/2026');
  });

  it('converts displayed closed intervals to UTC before querying', () => {
    expect(
      createTodayStatisticsQuery('2026-08-28T03:47:19.000Z', 'Africa/Lagos'),
    ).toEqual({
      from: '2026-08-27T23:00:00.000Z',
      to: '2026-08-28T03:47:19.000Z',
    });
    expect(
      createStatisticsRangeQuery(
        ['2026-08-22 00:00:00', '2026-08-28 04:47:19'],
        'DAY',
        'Africa/Lagos',
      ),
    ).toEqual({
      from: '2026-08-21T23:00:00.000Z',
      granularity: 'DAY',
      timezone: 'Africa/Lagos',
      to: '2026-08-28T03:47:19.000Z',
    });
  });

  it('enforces seven-day hourly and ninety-day daily limits', () => {
    expect(isStatisticsRangeAllowed(null, 'DAY', 'UTC')).toBe(false);
    expect(
      isStatisticsRangeAllowed(
        ['2026-08-01 00:00:00', '2026-08-08 00:00:00'],
        'HOUR',
        'UTC',
      ),
    ).toBe(true);
    expect(
      isStatisticsRangeAllowed(
        ['2026-08-01 00:00:00', '2026-08-08 00:00:01'],
        'HOUR',
        'UTC',
      ),
    ).toBe(false);
    expect(
      isStatisticsRangeAllowed(
        ['2026-01-01 00:00:00', '2026-04-01 00:00:00'],
        'DAY',
        'UTC',
      ),
    ).toBe(true);
    expect(
      isStatisticsRangeAllowed(
        ['2026-01-01 00:00:00', '2026-04-01 00:00:01'],
        'DAY',
        'UTC',
      ),
    ).toBe(false);
    expect(
      isStatisticsRangeAllowed(
        ['2026-08-04 00:00:00', '2026-11-02 00:00:00'],
        'DAY',
        'America/New_York',
      ),
    ).toBe(true);
  });
});
