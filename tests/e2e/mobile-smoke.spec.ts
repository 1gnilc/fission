import type { Page } from 'playwright/test';

import { expect, test } from 'playwright/test';

const PASSWORD = 'Strong#456';

test('Customer registration, self-service, Team, and invitation sharing work on Mobile', async ({
  page,
}) => {
  test.setTimeout(120_000);
  const phone = `7${String(Date.now()).slice(-10)}`;

  await page.goto('/#/team');
  await expect(page.getByText('Invitation information')).toHaveCount(0);
  await page.getByRole('button', { name: 'Go to sign in' }).click();
  await page.getByRole('button', { name: 'Create an account' }).click();
  await expect(page).toHaveURL(/\/#\/register\?/u);
  await expect(page.locator('input[name="inviteCode"]')).toBeVisible();

  await page.locator('input[name="phone"]').fill(phone);
  await page.locator('input[name="password"]').fill(PASSWORD);
  await page.locator('input[name="confirmation"]').fill(PASSWORD);
  await page.locator('input[name="inviteCode"]').fill('123456');
  await page.getByText('I have read and agree to the').click();
  await page.getByRole('button', { name: 'Create account' }).click();

  await expect(page).toHaveURL(/\/#\/team$/u);
  await expect(page.getByText('Invitation information')).toBeVisible();
  const invitationCode = await page.locator('.team-page__code').innerText();
  expect(invitationCode).toMatch(/^(?!000000$)\d{6}$/u);
  const canonicalPath = `/#/register?inviteCode=${invitationCode}`;
  await expect(page.locator('.team-page__link')).toContainText(canonicalPath);

  await page.goto('/#/my/profile');
  await expect(page.locator('input[name="phoneIdentity"]')).toHaveValue(
    `+234 ${phone}`,
  );
  await page.locator('input[name="nickname"]').fill('Mobile E2E');
  await page.getByRole('button', { name: 'Back' }).click();
  const unsavedDialog = page.getByRole('dialog').filter({
    hasText: 'Discard unsaved profile changes?',
  });
  await unsavedDialog.getByRole('button', { name: 'Cancel' }).click();
  await expect(page.locator('input[name="nickname"]')).toHaveValue(
    'Mobile E2E',
  );
  await page.getByRole('button', { name: 'Save profile' }).click();
  await expect(page.getByText('Profile updated')).toBeVisible();

  await page.goto('/#/my/password');
  await page.locator('input[name="currentPassword"]').fill(PASSWORD);
  await page.locator('input[name="newPassword"]').fill(PASSWORD);
  await page.locator('input[name="confirmPassword"]').fill(PASSWORD);
  await page.getByRole('button', { name: 'Verify' }).click();
  await expect(page.getByText('Password updated')).toBeVisible();
  await expect(page.locator('input[name="currentPassword"]')).toHaveValue('');
  await expect(page).toHaveURL(/\/#\/my\/password$/u);

  await page.goto('/#/my/payment-password');
  await enterPaymentPassword(page, 'New payment password', '012345');
  await enterPaymentPassword(page, 'Confirm new payment password', '012345');
  const paymentPasswordSubmit = page.getByRole('button', { name: 'Verify' });
  await expect(paymentPasswordSubmit).toBeEnabled();
  await paymentPasswordSubmit.click();
  await expect(page.getByText('Password updated')).toBeVisible();
  await expect(
    page.getByRole('button', { name: 'Current payment password' }),
  ).toBeVisible();

  await page.goto('/#/team');
  await expect(page.locator('.team-page__code')).toHaveText(invitationCode);
  await page.getByRole('link', { name: 'Open invitation QR code' }).click();
  await expect(page).toHaveURL(/\/#\/invite$/u);
  await expect(page.locator('.invite-page__link')).toContainText(canonicalPath);
  const qrImage = page.getByRole('img', { name: 'Invitation QR code' });
  await expect(qrImage).toBeVisible();
  await expect(qrImage).toHaveAttribute('src', /^data:image\/png;base64,/u);

  await page.goto('/#/team');
  await page.getByRole('link', { name: /L1/u }).click();
  await expect(page).toHaveURL(/\/#\/team\/members\/L1$/u);
  await page.getByRole('tab', { name: 'L2' }).click();
  await expect(page).toHaveURL(/\/#\/team\/members\/L2$/u);
  await page.goBack();
  await expect(page).toHaveURL(/\/#\/team$/u);

  await page.setViewportSize({ height: 740, width: 320 });
  for (const locale of ['简体中文', 'Hausa', 'Yorùbá', 'English']) {
    await page.goto('/#/my/language');
    await page.getByRole('radio', { name: locale }).click();
    await page.goto('/#/team');
    await expect(page.locator('.team-page__code')).toHaveText(invitationCode);
    expect(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= window.innerWidth,
      ),
    ).toBe(true);
  }
});

async function enterPaymentPassword(
  page: Page,
  fieldName: string,
  value: string,
) {
  await page.getByRole('button', { exact: true, name: fieldName }).click();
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
