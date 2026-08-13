import { describe, expect, it } from 'vitest';

import inviteEnUS from '#/locales/langs/en-US/invite.json';
import teamEnUS from '#/locales/langs/en-US/team.json';
import aboutUsHaNG from '#/locales/langs/ha-NG/aboutUs.json';
import privacyPolicyHaNG from '#/locales/langs/ha-NG/privacyPolicy.json';
import teamHaNG from '#/locales/langs/ha-NG/team.json';
import aboutUsYoNG from '#/locales/langs/yo-NG/aboutUs.json';
import privacyPolicyYoNG from '#/locales/langs/yo-NG/privacyPolicy.json';
import teamYoNG from '#/locales/langs/yo-NG/team.json';
import aboutUsZhCN from '#/locales/langs/zh-CN/aboutUs.json';
import teamZhCN from '#/locales/langs/zh-CN/team.json';

describe('locale content', () => {
  it('translates long-form company and referral tier copy', () => {
    const englishLocation =
      'Novum is located in Brookfield Square, New York. The project launched in July 2026 and plans to list on the New York Stock Exchange in 2028.';

    expect(aboutUsZhCN.introduction.location).not.toBe(englishLocation);
    expect(aboutUsHaNG.introduction.location).not.toBe(englishLocation);
    expect(aboutUsYoNG.introduction.location).not.toBe(englishLocation);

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

  it('does not expose internal English domain terms in local policies', () => {
    expect(JSON.stringify(privacyPolicyHaNG)).not.toMatch(
      /Customer Phone Identity|Customer Session/,
    );
    expect(JSON.stringify(privacyPolicyYoNG)).not.toMatch(
      /Customer Phone Identity|Customer Session/,
    );
  });
});
