import { describe, expect, it } from 'vitest';

import inviteEnUS from '#/locales/langs/en-US/invite.json';
import teamEnUS from '#/locales/langs/en-US/team.json';
import withdrawEnUS from '#/locales/langs/en-US/withdraw.json';
import privacyPolicyHaNG from '#/locales/langs/ha-NG/privacyPolicy.json';
import teamHaNG from '#/locales/langs/ha-NG/team.json';
import privacyPolicyYoNG from '#/locales/langs/yo-NG/privacyPolicy.json';
import teamYoNG from '#/locales/langs/yo-NG/team.json';
import teamZhCN from '#/locales/langs/zh-CN/team.json';

describe('locale business copy', () => {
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
    expect(withdrawEnUS.record.statuses.all).toBe('All');
    expect(withdrawEnUS.record.statuses.TRANSFER_FAILED).toBe('Failed');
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
