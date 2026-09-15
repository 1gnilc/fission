import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { describe, expect, it } from 'vitest';

const LOCALES = ['en-US', 'ha-NG', 'yo-NG', 'zh-CN'] as const;

function localeMessages(locale: (typeof LOCALES)[number]) {
  const readModule = (namespace: string) =>
    JSON.parse(
      readFileSync(
        resolve(
          process.cwd(),
          `apps/admin/src/locales/langs/${locale}/${namespace}.json`,
        ),
        'utf8',
      ),
    );
  return {
    customer: readModule('customer'),
    finance: readModule('finance'),
  } as {
    customer: {
      detail: { dailyEarningRateOverride: string };
      form: { dailyEarningRate: string };
    };
    finance: {
      fields: { createdRange: string };
      paymentChannel: { balanceUnknown: string };
      withdrawal: { recipientChangeReason: string };
    };
  };
}

function messageValues(value: unknown): string[] {
  if (typeof value === 'string') return [value];
  if (!value || typeof value !== 'object') return [];
  return Object.values(value).flatMap((item) => messageValues(item));
}

describe('finance locale content', () => {
  it.each(LOCALES)(
    'uses administrator-facing payment terminology in %s',
    (locale) => {
      const messages = localeMessages(locale);
      const financeText = messageValues(messages.finance).join('\n');

      expect(financeText).not.toMatch(/\b(?:Attempt|Provider)\b/iu);
      expect(financeText).not.toContain('提供方');
    },
  );

  it('uses concise Chinese form labels', () => {
    const messages = localeMessages('zh-CN');

    expect(messages.customer.form.dailyEarningRate).toBe('每日收益率（%）');
    expect(messages.customer.detail.dailyEarningRateOverride).toBe(
      '每日收益率',
    );
    expect(messages.finance.fields.createdRange).toBe('创建时间');
    expect(messages.finance.withdrawal.recipientChangeReason).toBe(
      '修改原因（选填）',
    );
  });

  it.each([
    ['en-US', 'Unknown'],
    ['ha-NG', 'Ba a sani ba'],
    ['yo-NG', 'Àìmọ̀'],
    ['zh-CN', '未知'],
  ] as const)('localizes an unknown Provider balance in %s', (locale, text) => {
    expect(localeMessages(locale).finance.paymentChannel.balanceUnknown).toBe(
      text,
    );
  });

  it.each(LOCALES)(
    'does not describe the Customer rate as an override in %s',
    (locale) => {
      const messages = localeMessages(locale);
      const rateLabels = [
        messages.customer.form.dailyEarningRate,
        messages.customer.detail.dailyEarningRateOverride,
      ].join('\n');

      expect(rateLabels).not.toMatch(/override|覆盖/iu);
    },
  );
});
