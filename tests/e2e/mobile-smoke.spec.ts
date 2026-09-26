import type { Page } from 'playwright/test';

import { Buffer } from 'node:buffer';

import { expect, test } from 'playwright/test';

const PASSWORD = 'Strong#456';

test('Lottery opens from Account and shows configured prizes and personal history', async ({
  page,
}, testInfo) => {
  test.setTimeout(120_000);
  const login = await page.request.post('/api/sys/admin/login', {
    data: { username: 'admin', password: '123456' },
  });
  const admin = await readApiResponse<{ accessToken: string }>(login);
  expect(admin.code).toBe(0);
  const headers = { Authorization: `Bearer ${admin.data.accessToken}` };
  const existingResponse = await page.request.post('/api/lottery-admin/page', {
    headers,
    data: { name: 'Invitation draw E2E', currentPage: 1, pageSize: 20 },
  });
  const existing = await readApiResponse<{
    list: { drawTime: string; id: string; name: string; startTime: string }[];
  }>(existingResponse);
  expect(existing.code).toBe(0);
  let roundId = existing.data.list.find(
    (item) =>
      item.name === 'Invitation draw E2E' &&
      Date.parse(item.startTime) <= Date.now() &&
      Date.parse(item.drawTime) > Date.now(),
  )?.id;
  if (!roundId) {
    const created = await page.request.post('/api/lottery-admin/create', {
      headers,
      data: {
        name: 'Invitation draw E2E',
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
  await page.goto('/#/my');
  await expect(
    page.getByRole('heading', { name: 'Account', exact: true }),
  ).toBeVisible();
  await page.screenshot({
    path: testInfo.outputPath('account-context.png'),
    fullPage: true,
  });
  await page.getByRole('link', { name: 'Lucky draw' }).click();
  await expect(page).toHaveURL(/\/#\/lottery$/u);
  await expect(
    page.getByRole('heading', { name: 'Invitation draw E2E' }),
  ).toBeVisible();
  await expect(page.getByText('125', { exact: true })).toBeVisible();
  await expect(page.getByText('Prize 10', { exact: true })).toBeVisible();
  await expect(page.getByText('No numbers yet', { exact: true })).toBeVisible();
  await page.screenshot({
    path: testInfo.outputPath('lottery-mobile.png'),
    fullPage: true,
  });
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= window.innerWidth,
    ),
  ).toBe(true);
  for (const width of [320, 1280]) {
    await page.setViewportSize({ width, height: 900 });
    expect(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= window.innerWidth,
      ),
    ).toBe(true);
    await page.screenshot({
      path: testInfo.outputPath(`lottery-${width}.png`),
      fullPage: true,
      scale: 'css',
    });
  }
  await page.getByRole('link', { name: 'My participation history' }).click();
  await expect(page).toHaveURL(/\/#\/lottery\/history$/u);
  await expect(
    page.getByText('No past entries', { exact: true }),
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
