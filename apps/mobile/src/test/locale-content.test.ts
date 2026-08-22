import { describe, expect, it } from 'vitest';

import { FinanceApi } from '#/api/core/finance';
import aboutUsEnUS from '#/locales/langs/en-US/aboutUs.json';
import inviteEnUS from '#/locales/langs/en-US/invite.json';
import ledgerEnUS from '#/locales/langs/en-US/ledger.json';
import teamEnUS from '#/locales/langs/en-US/team.json';
import aboutUsHaNG from '#/locales/langs/ha-NG/aboutUs.json';
import ledgerHaNG from '#/locales/langs/ha-NG/ledger.json';
import privacyPolicyHaNG from '#/locales/langs/ha-NG/privacyPolicy.json';
import teamHaNG from '#/locales/langs/ha-NG/team.json';
import aboutUsYoNG from '#/locales/langs/yo-NG/aboutUs.json';
import ledgerYoNG from '#/locales/langs/yo-NG/ledger.json';
import privacyPolicyYoNG from '#/locales/langs/yo-NG/privacyPolicy.json';
import teamYoNG from '#/locales/langs/yo-NG/team.json';
import aboutUsZhCN from '#/locales/langs/zh-CN/aboutUs.json';
import ledgerZhCN from '#/locales/langs/zh-CN/ledger.json';
import teamZhCN from '#/locales/langs/zh-CN/team.json';

describe('locale content', () => {
  it('localizes About Us interface states without bundled editorial Content', () => {
    for (const messages of [
      aboutUsEnUS,
      aboutUsZhCN,
      aboutUsHaNG,
      aboutUsYoNG,
    ]) {
      expect(Object.keys(messages).toSorted()).toEqual([
        'empty',
        'loadFailed',
        'retry',
        'title',
      ]);
      expect(messages.empty).toBeTruthy();
      expect(messages.loadFailed).toBeTruthy();
      expect(messages.retry).toBeTruthy();
      expect(messages.title).toBeTruthy();
    }

    expect(aboutUsZhCN.empty).not.toBe(aboutUsEnUS.empty);
    expect(aboutUsHaNG.empty).not.toBe(aboutUsEnUS.empty);
    expect(aboutUsYoNG.empty).not.toBe(aboutUsEnUS.empty);
  });

  it('translates long-form referral tier copy', () => {
    for (const messages of [teamZhCN, teamHaNG, teamYoNG]) {
      expect(messages.referralTier.dailyCheckInRequirements).not.toBe(
        teamEnUS.referralTier.dailyCheckInRequirements,
      );
      expect(messages.referralTier.dailyScreenshotRequirement).not.toBe(
        teamEnUS.referralTier.dailyScreenshotRequirement,
      );
    }
  });

  it('uses Referral Tier terminology without Membership aliases', () => {
    for (const messages of [teamEnUS, teamZhCN, teamHaNG, teamYoNG]) {
      expect(JSON.stringify(messages)).not.toMatch(/membership/i);
    }
  });

  it('describes rewards from every successful deposit', () => {
    expect(inviteEnUS.level1Commission).toContain('every successful deposit');
    expect(inviteEnUS.level2Commission).toContain('every successful deposit');
    expect(inviteEnUS.level3Commission).toContain('every successful deposit');
  });

  it('uses concise finance status labels', () => {
    expect(ledgerEnUS.statuses.all).toBe('All');
    expect(ledgerEnUS.statuses.TRANSFER_FAILED).toBe('Failed');
  });

  it('exposes Company Reward as a localized Mobile ledger type', () => {
    expect(FinanceApi.LedgerTypes).toContain('COMPANY_REWARD');
    for (const messages of [ledgerEnUS, ledgerZhCN, ledgerHaNG, ledgerYoNG]) {
      expect(messages.types.COMPANY_REWARD).toBeTruthy();
    }
  });

  it('localizes every Mobile ledger type', () => {
    for (const messages of [ledgerEnUS, ledgerZhCN, ledgerHaNG, ledgerYoNG]) {
      for (const type of FinanceApi.LedgerTypes) {
        expect(messages.types[type]).toBeTruthy();
      }
    }
  });

  it('does not expose internal English domain terms in local policies', () => {
    expect(JSON.stringify(privacyPolicyHaNG)).not.toMatch(
      /Customer Phone Identity|Customer Session/,
    );
    expect(JSON.stringify(privacyPolicyYoNG)).not.toMatch(
      /Customer Phone Identity|Customer Session/,
    );
  });
});
