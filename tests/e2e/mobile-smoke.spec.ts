import type { Page } from 'playwright/test';

import { expect, test } from 'playwright/test';

const PASSWORD = 'Strong#456';

interface ApiEnvelope<T = unknown> {
  code: number;
  data: T;
}

// 在隔离 Server 中先设置注册赠金，再通过真实 Mobile 注册验证账户、团队和邀请链的连贯行为。
test('Customer registration, self-service, Team, and invitation sharing work on Mobile', async ({
  page,
}) => {
  test.setTimeout(120_000);
  // 每次执行使用新的手机号以避免与本轮其他场景冲突；依赖的数据仍仅存在于测试容器。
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
  await expect(page.getByText('Invitation information')).toHaveCount(0);
  await page.getByRole('button', { name: 'Go to sign in' }).click();
  await expect(page).toHaveURL(/\/#\/login\?/u);
  await page.getByRole('button', { name: 'Create an account' }).click();
  await expect(page).toHaveURL(/\/#\/register\?/u);
  await expect(page.locator('input[name="inviteCode"]')).toBeVisible();

  await page.locator('input[name="phone"]').fill(phone);
  await page.locator('input[name="password"]').fill(PASSWORD);
  await page.locator('input[name="confirmation"]').fill(PASSWORD);
  await page.locator('input[name="inviteCode"]').fill('666888');
  await page.getByRole('link', { name: 'Privacy Policy' }).click();
  await expect(page).toHaveURL(/\/#\/my\/privacy-policy$/u);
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
  await expect(page.getByText('Invitation information')).toBeVisible();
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
    '/#/my/bank-account',
    '/#/my/bank-account/options',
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

  await page.goto('/#/my/setting');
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

  await page.goto('/#/my/security/login-password');
  await page.locator('input[name="currentPassword"]').fill(PASSWORD);
  await page.locator('input[name="newPassword"]').fill(PASSWORD);
  await page.locator('input[name="confirmPassword"]').fill(PASSWORD);
  await page.getByRole('button', { name: 'Verify' }).click();
  await expect(page.getByText('Password updated')).toBeVisible();
  await expect(page).toHaveURL(/\/#\/my\/security$/u);
  await expect(page.locator('input[type="password"]')).toHaveCount(0);

  await page.goto('/#/my/security/payment-password');
  await enterPaymentPassword(page, 'New password', '012345');
  await enterPaymentPassword(page, 'Confirm new password', '012345');
  const paymentPasswordSubmit = page.getByRole('button', { name: 'Verify' });
  await expect(paymentPasswordSubmit).toBeEnabled();
  await paymentPasswordSubmit.click();
  await expect(page.getByText('Password updated')).toBeVisible();
  await expect(page).toHaveURL(/\/#\/my\/security$/u);
  await page.goto('/#/my/security/payment-password');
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
