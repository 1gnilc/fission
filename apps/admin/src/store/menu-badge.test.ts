import type { MenuRecordRaw } from '@vben/types';

import { nextTick } from 'vue';

import { useAccessStore } from '@vben/stores';

import { createPinia, setActivePinia } from 'pinia';
import { beforeEach, describe, expect, it } from 'vitest';

import { useMenuBadgeStore } from './menu-badge';

function financeMenus(configuredBadges = false): MenuRecordRaw[] {
  return [
    {
      ...(configuredBadges
        ? {
            badge: 'Configured',
            badgeType: 'normal' as const,
            badgeVariants: 'primary',
          }
        : {}),
      children: [
        {
          children: [
            {
              ...(configuredBadges
                ? {
                    badge: 'New',
                    badgeType: 'normal' as const,
                    badgeVariants: 'primary',
                  }
                : {}),
              name: 'Withdrawals',
              path: '/finance/review/withdrawal',
            },
            { name: 'Deposits', path: '/finance/review/deposit' },
          ],
          name: 'Review',
          path: '/finance/review',
        },
      ],
      name: 'Finance',
      path: '/finance',
    },
  ];
}

describe('administrator menu badges', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
  });

  it('aggregates leaf counts through three menu levels and caps displayed totals', () => {
    const accessStore = useAccessStore();
    accessStore.setAccessMenus(financeMenus());
    const badgeStore = useMenuBadgeStore();

    badgeStore.setMenuBadgeCounts({
      '/finance/review/deposit': 80,
      '/finance/review/withdrawal': 30,
    });

    expect(accessStore.getMenuByPath('/finance/review/deposit')).toMatchObject({
      badge: '80',
      badgeType: 'normal',
      badgeVariants: 'destructive',
    });
    expect(
      accessStore.getMenuByPath('/finance/review/withdrawal'),
    ).toMatchObject({
      badge: '30',
      badgeType: 'normal',
      badgeVariants: 'destructive',
    });
    expect(accessStore.getMenuByPath('/finance/review')).toMatchObject({
      badge: '99+',
      badgeType: 'normal',
      badgeVariants: 'destructive',
    });
    expect(accessStore.getMenuByPath('/finance')).toMatchObject({
      badge: '99+',
      badgeType: 'normal',
      badgeVariants: 'destructive',
    });

    badgeStore.setMenuBadgeCount('/finance/review/withdrawal', 10);

    expect(accessStore.getMenuByPath('/finance/review')?.badge).toBe('90');
    expect(accessStore.getMenuByPath('/finance')?.badge).toBe('90');
  });

  it.each([
    '30',
    '99+',
    -1,
    1.5,
    Number.NaN,
    Number.POSITIVE_INFINITY,
    Number.MAX_SAFE_INTEGER + 1,
  ])('excludes invalid child count %p from every parent total', (count) => {
    const accessStore = useAccessStore();
    accessStore.setAccessMenus(financeMenus());
    const badgeStore = useMenuBadgeStore();
    badgeStore.setMenuBadgeCounts({
      '/finance/review/deposit': 5,
      '/finance/review/withdrawal': 30,
    });

    const accepted = badgeStore.setMenuBadgeCount(
      '/finance/review/withdrawal',
      count,
    );

    expect(accepted).toBe(false);
    expect(
      accessStore.getMenuByPath('/finance/review/withdrawal')?.badge,
    ).toBeUndefined();
    expect(accessStore.getMenuByPath('/finance/review')?.badge).toBe('5');
    expect(accessStore.getMenuByPath('/finance')?.badge).toBe('5');
  });

  it('displays 99 exactly and caps 100 as 99+', () => {
    const accessStore = useAccessStore();
    accessStore.setAccessMenus(financeMenus());
    const badgeStore = useMenuBadgeStore();

    badgeStore.setMenuBadgeCount('/finance/review/withdrawal', 99);

    expect(accessStore.getMenuByPath('/finance/review')?.badge).toBe('99');
    expect(accessStore.getMenuByPath('/finance')?.badge).toBe('99');

    badgeStore.setMenuBadgeCount('/finance/review/withdrawal', 100);

    expect(accessStore.getMenuByPath('/finance/review')?.badge).toBe('99+');
    expect(accessStore.getMenuByPath('/finance')?.badge).toBe('99+');
  });

  it('hides ancestor badges after every descendant count reaches zero', () => {
    const accessStore = useAccessStore();
    accessStore.setAccessMenus(financeMenus());
    const badgeStore = useMenuBadgeStore();
    badgeStore.setMenuBadgeCounts({
      '/finance/review/deposit': 5,
      '/finance/review/withdrawal': 3,
    });

    badgeStore.setMenuBadgeCount('/finance/review/withdrawal', 0);

    expect(accessStore.getMenuByPath('/finance/review')?.badge).toBe('5');
    expect(accessStore.getMenuByPath('/finance')?.badge).toBe('5');

    badgeStore.setMenuBadgeCount('/finance/review/deposit', 0);

    expect(accessStore.getMenuByPath('/finance/review')?.badge).toBeUndefined();
    expect(accessStore.getMenuByPath('/finance')?.badge).toBeUndefined();
  });

  it('reapplies existing counts when the accessible menu tree is replaced', async () => {
    const accessStore = useAccessStore();
    const badgeStore = useMenuBadgeStore();
    badgeStore.setMenuBadgeCount('/finance/review/withdrawal', 4);

    accessStore.setAccessMenus(financeMenus());
    await nextTick();

    expect(accessStore.getMenuByPath('/finance/review/withdrawal')?.badge).toBe(
      '4',
    );
    expect(accessStore.getMenuByPath('/finance/review')?.badge).toBe('4');
    expect(accessStore.getMenuByPath('/finance')?.badge).toBe('4');
  });

  it('clears leaf and ancestor badges when the store resets', () => {
    const accessStore = useAccessStore();
    accessStore.setAccessMenus(financeMenus());
    const badgeStore = useMenuBadgeStore();
    badgeStore.setMenuBadgeCount('/finance/review/withdrawal', 4);

    badgeStore.$reset();

    expect(
      accessStore.getMenuByPath('/finance/review/withdrawal')?.badge,
    ).toBeUndefined();
    expect(accessStore.getMenuByPath('/finance/review')?.badge).toBeUndefined();
    expect(accessStore.getMenuByPath('/finance')?.badge).toBeUndefined();
  });

  it('restores configured server badges after dynamic counts reset', () => {
    const accessStore = useAccessStore();
    accessStore.setAccessMenus(financeMenus(true));
    const badgeStore = useMenuBadgeStore();
    badgeStore.setMenuBadgeCount('/finance/review/withdrawal', 4);

    badgeStore.$reset();

    expect(
      accessStore.getMenuByPath('/finance/review/withdrawal'),
    ).toMatchObject({
      badge: 'New',
      badgeType: 'normal',
      badgeVariants: 'primary',
    });
    expect(accessStore.getMenuByPath('/finance')).toMatchObject({
      badge: 'Configured',
      badgeType: 'normal',
      badgeVariants: 'primary',
    });
  });
});
