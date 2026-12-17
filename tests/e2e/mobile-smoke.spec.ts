import type { Page } from 'playwright/test';

import type { LotteryApi } from '../../apps/mobile/src/api/core/lottery';

import { Buffer } from 'node:buffer';

import { expect, test } from 'playwright/test';

const PASSWORD = 'Strong#456';

test('Lottery opens from Account and shows configured prizes and personal history', async ({
  page,
}, testInfo) => {
  test.setTimeout(120_000);
  page.setDefaultTimeout(15_000);
  const login = await page.request.post('/api/sys/admin/login', {
    data: { username: 'admin', password: '123456' },
  });
  const admin = await readApiResponse<{ accessToken: string }>(login);
  expect(admin.code).toBe(0);
  const headers = { Authorization: `Bearer ${admin.data.accessToken}` };
  const existingResponse = await page.request.post('/api/lottery-admin/page', {
    headers,
    data: { code: 'E2E-001', currentPage: 1, pageSize: 20 },
  });
  const existing = await readApiResponse<{
    list: { code: string; drawTime: string; id: string; startTime: string }[];
  }>(existingResponse);
  expect(existing.code).toBe(0);
  let roundId = existing.data.list.find(
    (item) =>
      item.code === 'E2E-001' &&
      Date.parse(item.startTime) <= Date.now() &&
      Date.parse(item.drawTime) > Date.now(),
  )?.id;
  if (!roundId) {
    const created = await page.request.post('/api/lottery-admin/create', {
      headers,
      data: {
        code: 'E2E-001',
        startTime: new Date(Date.now() - 60_000).toISOString(),
        drawTime: new Date(Date.now() + 3_600_000).toISOString(),
        virtualEntryCount: '125',
        prizes: Array.from({ length: 10 }, (_, index) => ({
          tier: index + 1,
          slotCount: 1,
          amount: '100.00',
        })),
      },
    });
    const round = await readApiResponse<string>(created);
    expect(round.code).toBe(0);
    roundId = round.data;
  }
  const enabled = await page.request.post(
    `/api/lottery-admin/enable/${roundId}`,
    { headers, data: {} },
  );
  const enabledBody = await readApiResponse(enabled);
  expect(enabledBody.code).toBe(0);
  await signInNewCustomer(page);
  await page.goto('/#/my');
  await expect(
    page.getByRole('heading', { name: 'Account', exact: true }),
  ).toBeVisible();
  await page.evaluate(() => window.scrollTo({ top: 0, behavior: 'instant' }));
  await page.screenshot({
    path: testInfo.outputPath('account-context.png'),
    fullPage: true,
  });
  await page.getByRole('link', { name: 'Lottery' }).click();
  await expect(page).toHaveURL(/\/#\/lottery$/u);
  await expect(page.getByText('Round E2E-001', { exact: true })).toBeVisible();
  await expect(page.getByText('125', { exact: true })).toBeVisible();
  await expect(page.getByText('No numbers yet', { exact: true })).toBeVisible();

  for (const width of [375, 430]) {
    await page.setViewportSize({ width, height: 844 });
    await expect(
      page.getByRole('button', { name: 'Invite friends', exact: true }).first(),
    ).toBeInViewport();
    expect(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    ).toBe(true);
    await page.evaluate(() => window.scrollTo({ top: 0, behavior: 'instant' }));
    await page.screenshot({
      path: testInfo.outputPath(`lottery-home-${width}.png`),
      fullPage: true,
      scale: 'css',
    });
  }
  const tenthPrize = page.getByRole('button', {
    name: 'View 10th prize',
    exact: true,
  });
  const restingPosition = await tenthPrize.boundingBox();
  if (!restingPosition) throw new Error('The tenth prize must be rendered');
  await page.mouse.move(
    restingPosition.x + restingPosition.width / 2,
    restingPosition.y + restingPosition.height / 2,
  );
  await page.mouse.down();
  await tenthPrize.evaluate(async (button) => {
    await Promise.all(
      button.getAnimations().map((animation) => animation.finished),
    );
  });
  const pressedPosition = await tenthPrize.boundingBox();
  expect(pressedPosition).toEqual(restingPosition);
  await page.screenshot({
    path: testInfo.outputPath('lottery-wheel-pressed.png'),
    scale: 'css',
  });
  await page.mouse.up();
  const prize = page.getByRole('dialog');
  await expect(
    prize.getByRole('heading', { name: '10th prize', exact: true }),
  ).toBeVisible();
  await expect(prize).toContainText('₦100');
  await prize
    .getByRole('button', { name: 'See all prizes & rules', exact: true })
    .click();
  await expect(page).toHaveURL(/\/#\/lottery\/rewards$/u);
  await expect(page.getByRole('listitem')).toHaveCount(10);
  await expect(page.getByRole('listitem').first()).toContainText(
    '1st prize · 1 winning spot · ₦100',
  );
  await page
    .getByRole('button', { name: 'View 1st prize', exact: true })
    .click();
  const rewardPrize = page.getByRole('dialog');
  await expect(
    rewardPrize.getByRole('heading', { name: '1st prize', exact: true }),
  ).toBeVisible();
  await rewardPrize.getByRole('button', { name: 'Close', exact: true }).click();
  await page.getByText('When are results announced?', { exact: true }).click();
  await expect(
    page.getByText(/Winners are selected by the organiser/),
  ).toBeVisible();
  await page.evaluate(() => window.scrollTo({ top: 0, behavior: 'instant' }));
  await page.screenshot({
    path: testInfo.outputPath('lottery-rewards.png'),
    fullPage: true,
    scale: 'css',
  });

  await page.getByRole('button', { name: 'Back', exact: true }).click();
  await expect(page).toHaveURL(/\/#\/lottery$/u);
  await page
    .getByRole('button', { name: 'Invite friends', exact: true })
    .first()
    .click();
  await expect(page).toHaveURL(/\/#\/lottery\/invite$/u);
  await expect(page.locator('.lottery-invite__orbit img')).toBeVisible();
  await expect(page.locator('.lottery-invite__code strong')).toHaveText(
    /^(?!000000)\d{6}$/u,
  );
  await expect(
    page.getByLabel('Your invite link', { exact: true }),
  ).toHaveValue(/\/#\/register\?inviteCode=\d{6}$/u);
  await expect(page.locator('.lottery-invite__progress strong')).toHaveText([
    '0',
    '0',
  ]);
  await page.evaluate(() => window.scrollTo({ top: 0, behavior: 'instant' }));
  await page.screenshot({
    path: testInfo.outputPath('lottery-invite.png'),
    fullPage: true,
    scale: 'css',
  });
  await page
    .getByRole('button', { name: 'View invite card', exact: true })
    .click();
  const card = page.getByRole('dialog');
  await expect(
    card.getByRole('heading', { name: 'Your invite card', exact: true }),
  ).toBeVisible();
  await expect(card).toContainText('₦100');
  await card.getByRole('button', { name: /close/i }).click();

  await page.getByRole('button', { name: 'Back', exact: true }).click();
  await page.getByRole('link', { name: 'View all', exact: true }).click();
  await expect(page).toHaveURL(/\/#\/lottery\/history$/u);
  await expect(page.getByText('No entries yet', { exact: true })).toBeVisible();
  const filterRequest = page.waitForRequest(
    (request) =>
      request.url().endsWith('/api/lottery/my-entry/page') &&
      request.postDataJSON().result === 'WON',
  );
  await page.getByRole('tab', { name: 'Won', exact: true }).click();
  await filterRequest;
  await expect(
    page.getByText('No entries in this category', { exact: true }),
  ).toBeVisible();
  await page.evaluate(() => window.scrollTo({ top: 0, behavior: 'instant' }));
  await page.screenshot({
    path: testInfo.outputPath('lottery-history.png'),
    fullPage: true,
    scale: 'css',
  });
});

async function signInNewCustomer(page: Page) {
  const phone = `8${String(Date.now()).slice(-10)}`;
  const registration = await page.request.post('/api/customer/register', {
    data: {
      dialCode: '234',
      phone,
      password: PASSWORD,
      invitationCode: '666888',
    },
  });
  const registrationBody = await readApiResponse(registration);
  expect(registrationBody.code).toBe(0);
  await page.goto('/#/login');
  await page.locator('input[name="phone"]').fill(phone);
  await page.locator('input[name="password"]').fill(PASSWORD);
  await page.getByRole('button', { name: 'Sign in', exact: true }).click();
  await expect(page).not.toHaveURL(/\/#\/login/u);
}

test('Lottery result pages show published prizes and preserve the selected number', async ({
  page,
}, testInfo) => {
  test.setTimeout(90_000);
  page.setDefaultTimeout(15_000);
  await signInNewCustomer(page);
  const prizeTiers = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10] as const;
  const activity: LotteryApi.Activity = {
    id: '24',
    code: '2026-009',
    timeZone: 'Africa/Lagos',
    entryCount: '1268',
    progressStatus: 'IN_PROGRESS',
    startTime: '2026-09-01T00:00:00Z',
    drawTime: '2030-10-08T19:00:00Z',
    prizes: prizeTiers.map((tier) => ({
      tier,
      slotCount: tier === 1 ? 1 : 2,
      amount: tier === 1 ? '100000.00' : '50000.00',
    })),
  };
  const pending: LotteryApi.Entry = {
    number: 'A1B2C3',
    roundId: '24',
    roundCode: activity.code,
    timeZone: activity.timeZone,
    createTime: '2026-09-26T10:00:00Z',
    drawTime: activity.drawTime,
    progressStatus: 'IN_PROGRESS',
    tier: null,
    amount: null,
  };
  const won: LotteryApi.Entry = {
    ...pending,
    number: 'A1B2C3',
    roundId: '23',
    roundCode: '2026-008',
    drawTime: '2026-09-24T19:00:00Z',
    progressStatus: 'SETTLED',
    tier: 1,
    amount: '100000.25',
  };
  const notWon: LotteryApi.Entry = {
    ...won,
    number: 'Z9Y8X7',
    tier: null,
    amount: null,
  };
  const resultPages: Record<LotteryApi.EntryResult, LotteryApi.Entry[]> = {
    PENDING: [pending],
    WON: [won],
    NOT_WON: [notWon],
  };
  const allEntries = [pending, won, notWon];
  // These API facts cover browser routing and rendering. The real query and settlement contracts are covered by LotteryApiIT.
  await page.route('**/api/lottery/current', (route) =>
    route.fulfill({ json: { code: 0, data: activity } }),
  );
  await page.route('**/api/lottery/published', (route) =>
    route.fulfill({
      json: {
        code: 0,
        data: {
          id: '23',
          code: won.roundCode,
          timeZone: won.timeZone,
          drawTime: won.drawTime,
          winners: [
            {
              tier: 1,
              number: won.number,
              phone: '+234 ******4567',
              amount: '100000.25',
            },
            {
              tier: 2,
              number: '619273',
              phone: '+234 ******8291',
              amount: '50000.00',
            },
            {
              tier: 2,
              number: '619260',
              phone: '+234 ******0632',
              amount: '50000.00',
            },
            {
              tier: 3,
              number: '619250',
              phone: '+234 ******7410',
              amount: '20000.00',
            },
          ],
        },
      },
    }),
  );
  await page.route('**/api/lottery/my-entry/page', (route) => {
    const query: LotteryApi.EntryQuery = route.request().postDataJSON();
    let list = allEntries;
    if (query.number) {
      list = allEntries.filter((entry) => entry.number === query.number);
    }
    if (query.roundId) {
      list = list.filter((entry) => entry.roundId === query.roundId);
    }
    if (query.result) {
      const matchingNumbers = new Set(
        resultPages[query.result].map(
          (entry) => `${entry.roundId}:${entry.number}`,
        ),
      );
      list = list.filter((entry) =>
        matchingNumbers.has(`${entry.roundId}:${entry.number}`),
      );
    }
    return route.fulfill({
      json: {
        code: 0,
        data: {
          list,
          totalCount: list.length,
          currentPage: 1,
          pageSize: query.pageSize,
          totalPage: 1,
        },
      },
    });
  });
  await page.goto('/#/lottery');
  await expect(page.locator('.lottery-entries__link')).toContainText('A1B2C3');
  await expect(page.locator('.lottery-page__winner')).toHaveCount(3);
  await expect(page.locator('.lottery-page__result-link')).toContainText(
    'One of your numbers won',
  );
  await expect(page.locator('.lottery-page__result-link')).toHaveAttribute(
    'href',
    '#/lottery/entries/23/A1B2C3',
  );
  await page
    .getByRole('button', { name: 'View all winners', exact: true })
    .press('Enter');
  await expect(page.locator('.lottery-page__winner')).toHaveCount(4);
  await page
    .getByRole('button', { name: 'Show fewer', exact: true })
    .press('Enter');
  await page.evaluate(() => window.scrollTo({ top: 0, behavior: 'instant' }));
  await page.screenshot({
    path: testInfo.outputPath('lottery-published.png'),
    fullPage: true,
    scale: 'css',
  });
  await page.getByRole('link', { name: 'View all', exact: true }).click();
  await expect(page.locator('.lottery-entries__item')).toHaveCount(3);
  for (const width of [375, 430]) {
    await page.setViewportSize({ width, height: 844 });
    expect(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    ).toBe(true);
    await page.screenshot({
      path: testInfo.outputPath(`lottery-records-${width}.png`),
      fullPage: true,
      scale: 'css',
    });
  }
  await page.setViewportSize({ width: 375, height: 844 });
  await page.getByRole('tab', { name: 'Won', exact: true }).click();
  await expect(page.locator('.lottery-entries__item')).toHaveCount(1);
  await page.locator('.lottery-entries__link').click();
  await expect(page).toHaveURL(/\/#\/lottery\/entries\/23\/A1B2C3$/u);
  await expect(
    page.getByRole('heading', { name: 'You’ve won!', exact: true }),
  ).toBeVisible();
  await expect(page.locator('.lottery-detail__amount')).toHaveText(
    '₦100,000.25',
  );
  await expect(
    page.getByText('Added to your balance', { exact: true }),
  ).toBeVisible();
  await page.evaluate(() => window.scrollTo({ top: 0, behavior: 'instant' }));
  await page.screenshot({
    path: testInfo.outputPath('lottery-won.png'),
    fullPage: true,
    scale: 'css',
  });
  await page.goto('/#/lottery/entries/23/Z9Y8X7');
  await expect(
    page.getByRole('heading', { name: 'Not this time.', exact: true }),
  ).toBeVisible();
  await expect(page.locator('.lottery-detail__number strong')).toHaveText(
    'Z9Y8X7',
  );
  await page.evaluate(() => window.scrollTo({ top: 0, behavior: 'instant' }));
  await page.screenshot({
    path: testInfo.outputPath('lottery-not-won.png'),
    fullPage: true,
    scale: 'css',
  });
  await page.goto('/#/lottery/entries/24/A1B2C3');
  await expect(
    page.getByRole('heading', {
      name: 'Something to look forward to.',
      exact: true,
    }),
  ).toBeVisible();
  await expect(page.locator('.lottery-detail__amount')).toHaveCount(0);
  await page.evaluate(() => window.scrollTo({ top: 0, behavior: 'instant' }));
  await page.screenshot({
    path: testInfo.outputPath('lottery-pending.png'),
    fullPage: true,
    scale: 'css',
  });
  await page.goto('/#/lottery/entries/23/ABC123');
  await expect(
    page.getByText('This number isn’t in your entries.', { exact: true }),
  ).toBeVisible();
});

test('Lottery matches upcoming, inactive, empty and non-winning home states', async ({
  page,
}, testInfo) => {
  test.setTimeout(90_000);
  await signInNewCustomer(page);
  const round: LotteryApi.Activity = {
    id: 'STATE-24',
    code: '00024',
    timeZone: 'Africa/Lagos',
    entryCount: '1268',
    progressStatus: 'IN_PROGRESS',
    startTime: '2030-10-01T00:00:00Z',
    drawTime: '2030-10-08T19:00:00Z',
    prizes: ([1, 2, 3, 4, 5, 6, 7, 8, 9, 10] as const).map((tier) => ({
      tier,
      slotCount: 1,
      amount: '100000.00',
    })),
  };
  const previous: LotteryApi.Published = {
    id: 'STATE-23',
    code: '00023',
    timeZone: 'Africa/Lagos',
    drawTime: '2026-09-24T19:00:00Z',
    winners: ([1, 2, 3] as const).map((tier) => ({
      tier,
      number: `61928${tier}`,
      phone: '+234 ******4567',
      amount: '100000.00',
    })),
  };
  const lost: LotteryApi.Entry = {
    number: '619280',
    roundId: previous.id,
    roundCode: previous.code,
    timeZone: previous.timeZone,
    drawTime: previous.drawTime,
    createTime: '2026-09-23T10:00:00Z',
    progressStatus: 'SETTLED',
    tier: null,
    amount: null,
  };
  let activity: LotteryApi.Activity | null = round;
  let published: LotteryApi.Published | null = null;
  let entries: LotteryApi.Entry[] = [];
  await page.route('**/api/lottery/current', (route) =>
    route.fulfill({ json: { code: 0, data: activity } }),
  );
  await page.route('**/api/lottery/published', (route) =>
    route.fulfill({ json: { code: 0, data: published } }),
  );
  await page.route('**/api/lottery/my-entry/page', (route) => {
    const query: LotteryApi.EntryQuery = route.request().postDataJSON();
    const list = entries.filter(
      (entry) =>
        (!query.roundId || entry.roundId === query.roundId) &&
        (!query.number || entry.number === query.number) &&
        (!query.result || query.result === 'NOT_WON'),
    );
    return route.fulfill({
      json: {
        code: 0,
        data: {
          list,
          totalCount: list.length,
          currentPage: 1,
          pageSize: 20,
          totalPage: 1,
        },
      },
    });
  });
  await page.setViewportSize({ width: 375, height: 844 });
  await page.goto('/#/lottery');
  await expect(page.getByText('Round 00024', { exact: true })).toBeVisible();
  await expect(page.getByText('No numbers yet', { exact: true })).toBeVisible();
  await page
    .locator('.lottery-entries')
    .getByRole('button', { name: 'Invite friends', exact: true })
    .click();
  await expect(page).toHaveURL(/\/#\/lottery\/invite$/u);
  await expect(page.locator('.lottery-invite__progress strong')).toHaveText([
    '0',
    '0',
  ]);
  activity = { ...round, progressStatus: 'NOT_STARTED' };
  await page.goto('/#/lottery');
  await expect(page.locator('.lottery-screen__notice')).toContainText(
    'This round opens at',
  );
  await page.screenshot({
    path: testInfo.outputPath('lottery-upcoming-375.png'),
    fullPage: true,
    scale: 'css',
  });
  await page.goto('/#/lottery/history');
  await expect(page.getByText('No entries yet', { exact: true })).toBeVisible();
  await page
    .locator('.lottery-entries')
    .getByRole('button', { name: 'Invite friends', exact: true })
    .click();
  await expect(page).toHaveURL(/\/#\/lottery\/invite$/u);
  await expect(page.locator('.lottery-screen__notice')).toBeVisible();
  activity = null;
  await page.goto('/#/lottery');
  await expect(
    page.getByRole('heading', {
      name: 'A new draw is on the way',
      exact: true,
    }),
  ).toBeVisible();
  await expect(page.locator('.lottery-wheel')).toHaveCount(0);
  await expect(
    page.getByRole('button', { name: 'Invite friends', exact: true }),
  ).toHaveCount(0);
  await expect(page.locator('.lottery-action-bar')).toContainText(
    'View my entries',
  );
  await page.screenshot({
    path: testInfo.outputPath('lottery-inactive-no-results.png'),
    fullPage: true,
    scale: 'css',
  });
  published = previous;
  await page.reload();
  await expect(page.locator('.lottery-page__winner')).toHaveCount(3);
  for (const width of [375, 430]) {
    await page.setViewportSize({ width, height: 844 });
    expect(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    ).toBe(true);
    await page.screenshot({
      path: testInfo.outputPath(`lottery-inactive-${width}.png`),
      fullPage: true,
      scale: 'css',
    });
  }
  await page
    .locator('.lottery-page__inactive')
    .getByRole('button', { name: 'View my entries', exact: true })
    .click();
  await expect(page).toHaveURL(/\/#\/lottery\/history$/u);
  await expect(page.getByText('No entries yet', { exact: true })).toBeVisible();
  await expect(page.locator('.lottery-action-bar')).toHaveCount(0);
  activity = round;
  entries = [lost];
  await page.goto('/#/lottery');
  await expect(page.locator('.lottery-page__result-link')).toContainText(
    'See how your numbers did',
  );
  await page.locator('.lottery-page__result-link').click();
  await expect(page).toHaveURL(/\/#\/lottery\/entries\/STATE-23\/619280$/u);
  await expect(
    page.getByRole('heading', { name: 'Not this time.', exact: true }),
  ).toBeVisible();
});

interface ApiEnvelope<T = unknown> {
  code: number;
  data: T;
}

declare global {
  interface Window {
    __thirdPartySupportLoads?: number;
  }
}

async function readApiResponse<T = unknown>(response: {
  json: () => Promise<unknown>;
}) {
  return (await response.json()) as ApiEnvelope<T>;
}

test('Customer registration, self-service, Team, and invitation sharing work on Mobile', async ({
  page,
}) => {
  test.setTimeout(120_000);
  const phone = `7${String(Date.now()).slice(-10)}`;

  const adminLogin = await page.request.post('/api/sys/admin/login', {
    data: { password: '123456', username: 'admin' },
  });
  const adminSession = (await adminLogin.json()) as ApiEnvelope<{
    accessToken: string;
  }>;
  expect(adminSession.code).toBe(0);
  const settingUpdate = await page.request.post('/api/setting/reg/update', {
    data: { regGiftAmount: '25.50' },
    headers: { Authorization: `Bearer ${adminSession.data.accessToken}` },
  });
  const settingUpdateBody = (await settingUpdate.json()) as ApiEnvelope;
  expect(settingUpdateBody.code).toBe(0);

  await page.goto('/#/team');
  await page.waitForLoadState('networkidle');
  await expect(
    page.getByRole('region', { exact: true, name: 'Invitation information' }),
  ).toHaveCount(0);
  await page.getByRole('button', { name: 'Go to sign in' }).click();
  await expect(page).toHaveURL(/\/#\/login\?/u);
  await page.getByRole('button', { exact: true, name: 'Sign up' }).click();
  await expect(page).toHaveURL(/\/#\/register\?/u);
  await expect(page.locator('input[name="inviteCode"]')).toBeVisible();

  await page.locator('input[name="phone"]').fill(phone);
  await page.locator('input[name="password"]').fill(PASSWORD);
  await page.locator('input[name="confirmation"]').fill(PASSWORD);
  await page.locator('input[name="inviteCode"]').fill('666888');
  await page.getByRole('link', { name: 'Privacy Policy' }).click();
  await expect(page).toHaveURL(/\/#\/privacy-policy$/u);
  await page.getByRole('button', { name: 'Back' }).click();
  await expect(page.locator('input[name="phone"]')).toHaveValue(phone);
  await expect(page.locator('input[name="password"]')).toHaveValue(PASSWORD);
  await expect(page.locator('input[name="confirmation"]')).toHaveValue(
    PASSWORD,
  );
  await expect(page.locator('input[name="inviteCode"]')).toHaveValue('666888');
  await page.getByText('I have read and agree to the').click();
  await page.getByRole('button', { name: 'Create account' }).click();

  await expect(page).toHaveURL(/\/#\/team$/u);
  await expect(
    page.getByRole('region', { exact: true, name: 'Invitation information' }),
  ).toBeVisible();
  const invitationCode = await page.locator('.team-page__code').innerText();
  expect(invitationCode).toMatch(/^(?!000000$)\d{6}$/u);
  const canonicalPath = `/#/register?inviteCode=${invitationCode}`;
  await expect(page.locator('.team-page__link')).toContainText(canonicalPath);

  await page.goto('/#/fund');
  await expect(page.locator('.fund-page__summary-value').first()).toHaveText(
    '₦25.50',
  );

  for (const path of [
    '/#/fund/withdraw',
    '/#/bank-account',
    '/#/bank-account/bind?bank=select',
  ]) {
    await page.goto(path);
    const mobilePage = page.locator('main.mobile-page');
    await expect(mobilePage).toBeVisible();
    expect(
      await mobilePage.evaluate((element) => ({
        overflowX: getComputedStyle(element).overflowX,
        overflowY: getComputedStyle(element).overflowY,
      })),
    ).toEqual({ overflowX: 'clip', overflowY: 'visible' });
  }

  await expect(
    page.getByRole('heading', { exact: true, name: 'Select bank' }),
  ).toBeVisible();
  await page.getByRole('button', { exact: true, name: 'Cancel' }).click();
  await expect(page).toHaveURL(/\/#\/bank-account\/bind$/u);
  await expect(page.locator('input[name="accountHolder"]')).toBeVisible();

  await page.goto('/#/setting');
  await expect(page.locator('.setting-page__identity')).toContainText(
    `+234 ${phone}`,
  );
  await page.locator('[data-setting="nickname"]').click();
  await page.locator('input[name="nickname"]').fill('Mobile E2E');
  await page
    .getByRole('dialog')
    .getByRole('button', { name: /^(Confirm|OK)$/ })
    .click();
  await page.getByRole('button', { name: 'Back' }).click();
  const unsavedDialog = page.getByRole('dialog').filter({
    hasText: 'You have unsaved profile changes. Discard them?',
  });
  await unsavedDialog.getByRole('button', { name: 'Stay' }).click();
  await expect(page.locator('[data-setting="nickname"]')).toContainText(
    'Mobile E2E',
  );
  await page.getByRole('button', { name: 'Save profile' }).click();
  await expect(page.getByText('Profile saved')).toBeVisible();

  await page.goto('/#/security/login-password');
  await page.locator('input[name="currentPassword"]').fill(PASSWORD);
  await page.locator('input[name="newPassword"]').fill(PASSWORD);
  await page.locator('input[name="confirmPassword"]').fill(PASSWORD);
  await page.getByRole('button', { name: 'Verify' }).click();
  await expect(page.getByText('Password updated')).toBeVisible();
  await expect(page).toHaveURL(/\/#\/security$/u);
  await expect(page.locator('input[type="password"]')).toHaveCount(0);

  await page.goto('/#/security/payment-password');
  await enterPaymentPassword(page, 'New password', '012345');
  await enterPaymentPassword(page, 'Confirm new password', '012345');
  const paymentPasswordSubmit = page.getByRole('button', { name: 'Verify' });
  await expect(paymentPasswordSubmit).toBeEnabled();
  await paymentPasswordSubmit.click();
  await expect(page.getByText('Password updated')).toBeVisible();
  await expect(page).toHaveURL(/\/#\/security$/u);
  await page.goto('/#/security/payment-password');
  await expect(
    page.getByRole('button', { name: /Old password/u }),
  ).toBeVisible();

  await page.goto('/#/fund');
  await page.locator('.fund-page__wallet').click();
  await expect(page.locator('.compute-wallet__balance')).toHaveText('₦0.00');
  await page.getByRole('button', { name: 'Store', exact: true }).click();
  const walletSheet = page.locator('.compute-wallet__sheet');
  await walletSheet.locator('input[name="amount"]').fill('10.00');
  await walletSheet.getByRole('button', { name: 'Store', exact: true }).click();
  await enterPaymentPassword(page, 'Payment password', '012345');
  await expect(walletSheet).not.toBeVisible();
  await expect(page.locator('.compute-wallet__balance')).toHaveText('₦10.00');
  await expect(page.locator('.compute-wallet__record').first()).toContainText(
    'Stored',
  );
  await page.goto('/#/fund');
  await expect(page.locator('.fund-page__summary-value').first()).toHaveText(
    '₦15.50',
  );
  await page.locator('.fund-page__wallet').click();
  await expect(page.locator('.compute-wallet__balance')).toHaveText('₦10.00');
  await page.getByRole('button', { name: 'Take out', exact: true }).click();
  await walletSheet.getByRole('button', { name: 'All', exact: true }).click();
  await walletSheet
    .getByRole('button', { name: 'Take out', exact: true })
    .click();
  await enterPaymentPassword(page, 'Payment password', '012345');
  await expect(walletSheet).not.toBeVisible();
  await expect(page.locator('.compute-wallet__balance')).toHaveText('₦0.00');
  await expect(page.locator('.compute-wallet__record').first()).toContainText(
    'Taken out',
  );

  await page.goto('/#/team');
  await expect(page.locator('.team-page__code')).toHaveText(invitationCode);
  await page.goto('/#/invite');
  await expect(page).toHaveURL(/\/#\/invite$/u);
  await expect(page.locator('.invite-page__link')).toContainText(canonicalPath);
  const qrImage = page.getByRole('img', { name: 'Invitation QR code' });
  await expect(qrImage).toBeVisible();
  await expect(qrImage).toHaveAttribute('src', /^data:image\/png;base64,/u);

  await page.goto('/#/team');
  await page.getByRole('tab', { name: 'L2' }).click();
  await expect(page).toHaveURL(/\/#\/team$/u);
  await expect(page.getByRole('tab', { name: 'L2' })).toHaveAttribute(
    'aria-selected',
    'true',
  );

  await page.setViewportSize({ height: 740, width: 320 });
  let currentLocale = 'English';
  for (const locale of ['Hausa', 'Yorùbá', 'English']) {
    await page
      .getByRole('button', { exact: true, name: currentLocale })
      .click();
    await page
      .locator('.van-action-sheet__item')
      .filter({ hasText: locale })
      .click();
    currentLocale = locale;
    await expect(page.locator('.team-page__code')).toHaveText(invitationCode);
    await page.goto('/#/fund');
    await expect(page.locator('.fund-page__summary-value').first()).toHaveText(
      '₦25.50',
    );
    expect(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= window.innerWidth,
      ),
    ).toBe(true);
    await page.goto('/#/team');
  }
});

test('shared rich text and third-party support preserve authored content across Mobile routes', async ({
  page,
}) => {
  test.setTimeout(120_000);
  const scriptUrl = 'https://support.example.test/client.js?tenant=fission-e2e';
  const imageUrl = 'https://content.example.test/small.png?version=1';
  await page.route(scriptUrl, async (route) => {
    await route.fulfill({
      body: 'window.__thirdPartySupportLoads = (window.__thirdPartySupportLoads || 0) + 1;',
      contentType: 'text/javascript',
    });
  });
  await page.route(imageUrl, async (route) => {
    await route.fulfill({
      body: Buffer.from(
        'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Y9Zl1sAAAAASUVORK5CYII=',
        'base64',
      ),
      contentType: 'image/png',
    });
  });

  const adminLogin = await page.request.post('/api/sys/admin/login', {
    data: { password: '123456', username: 'admin' },
  });
  const admin = await readApiResponse<{ accessToken: string }>(adminLogin);
  const adminHeaders = {
    Authorization: `Bearer ${admin.data.accessToken}`,
  };
  const previousResponse = await page.request.post(
    '/api/content/customer-support',
  );
  const previous = await readApiResponse<{
    supportHours: string;
    telegramBotLink: null | string;
    telegramChannelLink: null | string;
    telegramSupportLink: null | string;
  }>(previousResponse);
  const longCode = '0123456789'.repeat(60);
  const body =
    '<h1>Primary heading</h1><h4>Fourth heading</h4>' +
    '<p><span style="color: #123abc; font-size: 22px"><strong>Authored emphasis</strong></span></p>' +
    '<p>Authored  whitespace</p>' +
    '<p>First line</p><p>Second line</p><p></p><p>After blank line</p>' +
    '<p>Soft first<br>Soft second</p>' +
    '<blockquote>Native quotation</blockquote>' +
    '<p><a href="https://example.com/native">Native link</a></p>' +
    '<ol start="3"><li>Third item</li><li>Fourth item</li></ol>' +
    `<pre><code class="language-js">${longCode}</code></pre>` +
    `<img src="${imageUrl}" width="32" height="18" alt="Small editorial image">`;

  try {
    const settingUpdate = await page.request.post(
      '/api/setting/customer-support/update',
      {
        data: {
          supportHours: previous.data.supportHours,
          telegramBotLink: previous.data.telegramBotLink,
          telegramChannelLink: previous.data.telegramChannelLink,
          telegramSupportLink: 'https://t.me/FissionSupport',
          thirdPartySupportScriptUrl: scriptUrl,
        },
        headers: adminHeaders,
      },
    );
    const settingUpdateBody = await readApiResponse(settingUpdate);
    expect(settingUpdateBody.code).toBe(0);
    const aboutUpdate = await page.request.post('/api/about-us/update', {
      data: { variants: [{ body, locale: 'en-US' }] },
      headers: adminHeaders,
    });
    const aboutUpdateBody = await readApiResponse(aboutUpdate);
    expect(aboutUpdateBody.code).toBe(0);

    await page.goto('/#/about-us');
    const richText = page.locator('.about-us-page__rich-text');
    await expect(richText).toBeVisible();
    await expect
      .poll(() => page.evaluate(() => window.__thirdPartySupportLoads))
      .toBe(1);
    const h1Size = await richText
      .locator('h1')
      .evaluate((element) =>
        Number.parseFloat(getComputedStyle(element).fontSize),
      );
    const h4Size = await richText
      .locator('h4')
      .evaluate((element) =>
        Number.parseFloat(getComputedStyle(element).fontSize),
      );
    expect(h1Size).toBeGreaterThan(h4Size);
    await expect(richText.locator('ol')).toHaveCSS(
      'list-style-type',
      'decimal',
    );
    await expect(richText.locator('span')).toHaveCSS('font-size', '22px');
    await expect(richText.locator('strong')).toHaveCSS(
      'color',
      'rgb(18, 58, 188)',
    );
    expect(await richText.locator('p').nth(1).innerText()).toBe(
      'Authored  whitespace',
    );
    const firstLine = await richText
      .getByText('First line', { exact: true })
      .boundingBox();
    const secondLine = await richText
      .getByText('Second line', { exact: true })
      .boundingBox();
    const afterBlankLine = await richText
      .getByText('After blank line', { exact: true })
      .boundingBox();
    expect(firstLine).not.toBeNull();
    expect(secondLine).not.toBeNull();
    expect(afterBlankLine).not.toBeNull();
    if (firstLine && secondLine && afterBlankLine) {
      expect(secondLine.y - firstLine.y).toBe(firstLine.height);
      expect(afterBlankLine.y - secondLine.y).toBe(firstLine.height * 2);
      const softBreak = await richText.getByText('Soft first').boundingBox();
      expect(softBreak?.height).toBe(firstLine.height * 2);
    }
    await expect(richText.locator('blockquote')).toHaveCSS(
      'border-left-width',
      '0px',
    );
    await expect(richText.locator('pre')).toHaveCSS(
      'background-color',
      'rgba(0, 0, 0, 0)',
    );
    await expect(richText.locator('pre')).toHaveCSS('border-radius', '0px');
    await expect(richText.locator('a')).toHaveCSS(
      'text-decoration-line',
      'underline',
    );
    const imageBox = await richText
      .getByAltText('Small editorial image')
      .boundingBox();
    expect(imageBox?.width).toBeLessThanOrEqual(32);
    expect(
      await richText
        .locator('pre')
        .evaluate((element) => element.scrollWidth > element.clientWidth),
    ).toBe(true);
    expect(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= window.innerWidth,
      ),
    ).toBe(true);

    await page.goto('/#/service');
    await expect(
      page.locator('a[href="https://t.me/FissionSupport"]'),
    ).toBeVisible();
    await page.goto('/#/about-us');
    expect(await page.evaluate(() => window.__thirdPartySupportLoads)).toBe(1);
  } finally {
    await page.request.post('/api/setting/customer-support/update', {
      data: {
        supportHours: previous.data.supportHours,
        telegramBotLink: previous.data.telegramBotLink,
        telegramChannelLink: previous.data.telegramChannelLink,
        telegramSupportLink: previous.data.telegramSupportLink,
        thirdPartySupportScriptUrl: null,
      },
      headers: adminHeaders,
    });
  }
});

async function enterPaymentPassword(
  page: Page,
  fieldName: string,
  value: string,
) {
  await page
    .getByRole('button', { exact: true, name: `${fieldName} 0/6` })
    .click();
  for (const digit of value) {
    await page
      .locator('.van-number-keyboard')
      .getByRole('button', {
        name: digit,
        exact: true,
      })
      .tap();
  }
}

test('VIP progress, repeat purchases and daily work use the same customer and product', async ({
  page,
}, testInfo) => {
  test.setTimeout(120_000);
  const admin = await readApiResponse<{ accessToken: string }>(
    await page.request.post('/api/sys/admin/login', {
      data: { password: '123456', username: 'admin' },
    }),
  );
  const headers = { Authorization: `Bearer ${admin.data.accessToken}` };
  async function configure(path: string, data: object) {
    const response = await page.request.post(`/api/${path}`, { data, headers });
    const result = await readApiResponse(response);
    expect(result.code, path).toBe(0);
  }
  await configure('setting/reg/update', { regGiftAmount: '25.50' });
  await configure('setting/vip-level/update', {
    rules: Array.from({ length: 10 }, (_, i) => ({
      experienceThreshold: String((i + 1) * 2),
      vipBonusRate: (i / 10).toFixed(2),
      vipLevel: i + 1,
    })),
  });
  await configure('setting/work/update', {
    allowedWeekdays: [
      'MONDAY',
      'TUESDAY',
      'WEDNESDAY',
      'THURSDAY',
      'FRIDAY',
      'SATURDAY',
      'SUNDAY',
    ],
    timeZone: 'Africa/Lagos',
  });
  const code = `VIP_${Date.now()}`;
  await configure('market/category/create', { code, name: code });
  const categories = await readApiResponse<{ code: string; id: string }[]>(
    await page.request.post('/api/market/category/list', { headers }),
  );
  const categoryId = categories.data.find(
    (category) => category.code === code,
  )?.id;
  await configure('market/product/create', {
    amount: '5.25',
    categoryId,
    dailyEarningRate: '1.00',
    image: 'images/e2e-product.png',
    maxActiveOrders: 2,
    name: code,
    periodDays: 30,
    priority: 1,
    status: 'ENABLED',
  });
  await page.route(
    'https://images.example.test/images/e2e-product.png',
    (route) =>
      route.fulfill({
        path: 'apps/mobile/src/assets/images/logo/logo-less.png',
      }),
  );
  await page.goto('/#/market');
  await expect(page.locator('.vip-level-entry')).toContainText(
    /sign in|log in/iu,
  );
  await signInNewCustomer(page);
  await page.goto('/#/market');
  const card = page.getByRole('article').filter({ hasText: code });
  const buy = card.getByRole('button', { name: 'Purchase now' });
  await buy.click();
  await expect(page).toHaveURL(/\/#\/security\/payment-password$/u);
  await enterPaymentPassword(page, 'New password', '012345');
  await enterPaymentPassword(page, 'Confirm new password', '012345');
  await page.getByRole('button', { name: 'Verify' }).click();
  await expect(page).toHaveURL(/\/#\/security$/u);
  await page.goto('/#/market');
  const work = card.getByRole('button', { name: 'Start work' });
  await expect(work).toHaveCount(0);
  for (const level of ['VIP2', 'VIP5']) {
    await buy.click();
    await expect(page.locator('.market-page__purchase-experience')).toHaveText(
      '+5.25',
    );
    await enterPaymentPassword(page, 'Payment password', '012345');
    const dialog = page.locator('.vip-upgrade-dialog');
    await expect(dialog.getByRole('heading')).toContainText(level);
    await dialog.locator('.vip-upgrade-dialog__dismiss').click();
    await expect(work).toBeEnabled();
    await expect(page.locator('.vip-level-entry__title')).toHaveText(level);
  }
  await expect(buy).toHaveCount(0);
  await work.click();
  await expect(page.getByText(/2 orders earned ₦0\.14/u)).toBeVisible();
  await expect(card).toContainText('₦0.14');
  await expect(
    card.getByRole('button', { name: "Today's work complete" }),
  ).toBeDisabled();
  await expect(page.getByText(/2 orders earned ₦0\.14/u)).toBeHidden();
  await page.goto('/#/my');
  await page.locator('.vip-level-entry').click();
  await expect(page).toHaveURL(/\/#\/vip-level$/u);
  await expect(page.getByRole('heading', { name: 'VIP5' })).toBeVisible();
  await expect(page.locator('.vip-level-page__experience')).toContainText(
    '10.5',
  );
  await expect(page.locator('tbody tr')).toHaveCount(10);
  await expect(page.locator('.vip-level-page__bonus')).toContainText('0.40%');
  await expect(
    page.locator('tr[aria-current="true"] td:last-child'),
  ).toHaveText('0.40%');
  await page.screenshot({
    path: testInfo.outputPath('vip-progress.png'),
    fullPage: true,
  });
  await page.goto('/#/market');
  await card.getByRole('button', { name: 'Product ledger' }).click();
  const earnings = page.locator('.product-ledger-page__entry--earning');
  await expect(earnings).toHaveCount(2);
  await expect(earnings.locator('.product-ledger-page__amount')).toHaveText([
    '+₦0.07',
    '+₦0.07',
  ]);
  await expect(page.locator('.product-ledger-page__bonus')).toHaveText([
    'Includes a VIP bonus of ₦0.02',
    'Includes a VIP bonus of ₦0.02',
  ]);
  await expect(page.locator('.product-ledger-page')).not.toContainText('%');
});

test('Cash Bonus starts from Home, restores progress and does not reopen on return', async ({
  page,
}, testInfo) => {
  test.setTimeout(90_000);
  const login = await page.request.post('/api/sys/admin/login', {
    data: { username: 'admin', password: '123456' },
  });
  const admin = await readApiResponse<{ accessToken: string }>(login);
  expect(admin.code).toBe(0);
  const headers = { Authorization: `Bearer ${admin.data.accessToken}` };
  const url = '/api/cash-bonus-admin/settings';
  const saved = await readApiResponse<Record<string, unknown>>(
    await page.request.post(url, { data: {}, headers }),
  );
  expect(saved.code).toBe(0);
  async function setEnabled(enabled: boolean) {
    const result = await page.request.post(`${url}/update`, {
      data: { ...saved.data, enabled },
      headers,
    });
    const update = await readApiResponse(result);
    expect(update.code).toBe(0);
  }

  await signInNewCustomer(page);
  try {
    await setEnabled(true);
    await page.goto('/#/');
    await page.reload();
    const promo = page.getByRole('dialog', { name: /cash bonus/iu });
    await expect(promo).toBeVisible();
    await page.screenshot({
      path: testInfo.outputPath('cash-bonus-popup.png'),
      scale: 'css',
    });
    await promo.getByRole('button', { name: 'Close', exact: true }).click();
    await page
      .getByRole('button', { name: /cash bonus.*get started/iu })
      .click();
    await expect(page).toHaveURL(/\/#\/cash-bonus$/u);
    const progress = page.getByRole('progressbar');
    await expect(progress).toHaveAttribute('aria-valuenow', '90');
    await expect(page.getByText('90%', { exact: true })).toBeVisible();
    await expect(page.getByText(/reach vip1/iu).first()).toBeVisible();
    await expect(page.getByText(/diamond/iu)).toHaveCount(0);
    await page.screenshot({
      path: testInfo.outputPath('cash-bonus-vip.png'),
      scale: 'css',
    });
    await page.goBack();
    await expect(page).toHaveURL(/\/#\/$/u);
    const banner = page.getByRole('button', { name: /cash bonus.*continue/iu });
    await expect(banner).toBeVisible();
    await expect(promo).not.toBeVisible();
    await banner.evaluate((item) =>
      item.scrollIntoView({ block: 'center', behavior: 'instant' }),
    );
    await page.screenshot({
      path: testInfo.outputPath('cash-bonus-banner.png'),
      scale: 'css',
    });
    await banner.click();
    await page.reload();
    await expect(progress).toHaveAttribute('aria-valuenow', '90');
  } finally {
    await setEnabled(Boolean(saved.data.enabled));
  }
});
