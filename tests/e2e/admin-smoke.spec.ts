import type { Page } from 'playwright/test';

import type { FinanceApi } from '../../apps/admin/src/api/system/finance';
import type { LotteryApi } from '../../apps/admin/src/api/system/lottery';

import { expect, test } from 'playwright/test';

interface ApiEnvelope<T = unknown> {
  code: number;
  data: T;
}

async function readApiResponse<T = unknown>(response: {
  json: () => Promise<unknown>;
}) {
  const body = await response.json();
  return body as ApiEnvelope<T>;
}

async function passSliderCaptcha(page: Page) {
  const action = page.locator('[name="captcha-action"]');
  const wrapper = action.locator('..');
  await expect(action).toBeVisible();
  await expect
    .poll(async () => {
      const currentActionBox = await action.boundingBox();
      const currentWrapperBox = await wrapper.boundingBox();
      if (!currentActionBox || !currentWrapperBox) {
        return Number.POSITIVE_INFINITY;
      }
      return Math.abs(currentActionBox.x - currentWrapperBox.x);
    })
    .toBeLessThanOrEqual(2);
  const actionBox = await action.boundingBox();
  const wrapperBox = await wrapper.boundingBox();
  if (!actionBox || !wrapperBox) throw new Error('Captcha is not measurable');

  await page.mouse.move(
    actionBox.x + actionBox.width / 2,
    actionBox.y + actionBox.height / 2,
  );
  await page.mouse.down();
  await page.mouse.move(
    wrapperBox.x + wrapperBox.width - actionBox.width / 2 - 2,
    actionBox.y + actionBox.height / 2,
    { steps: 8 },
  );
  await page.mouse.up();
  await expect(wrapper).toContainText(/Passed|验证通过/);
}

async function submitLogin(page: Page) {
  const responsePromise = page.waitForResponse(
    (response) =>
      response.request().method() === 'POST' &&
      response.url().endsWith('/api/sys/admin/login'),
  );
  await page.getByRole('button', { name: 'login' }).click();
  return responsePromise;
}

async function loginSuccessfully(
  page: Page,
  usernameValue: string,
  passwordValue: string,
) {
  await page.goto('/auth/login');
  await page
    .locator('input:not([type="checkbox"])')
    .first()
    .fill(usernameValue);
  await page.locator('input[type="password"]').first().fill(passwordValue);
  await passSliderCaptcha(page);
  const response = await submitLogin(page);
  const body = await readApiResponse<{
    accessToken: string;
    refreshToken: string;
  }>(response);
  expect(body.code).toBe(0);
  await expect(page).toHaveURL(/\/dashboard/);
  return body.data;
}

function rowContaining(page: Page, text: string) {
  return page.locator('.vxe-body--row').filter({ hasText: text });
}

test('VIP thresholds are saved as a complete set and survive reload', async ({
  page,
}, testInfo) => {
  test.setTimeout(90_000);
  await page.setViewportSize({ height: 1000, width: 1340 });
  await loginSuccessfully(page, 'admin', '123456');
  await page.goto('/system/vip-level');
  const thresholds = page.getByRole('textbox', {
    name: /Cumulative experience required for VIP|升级至 VIP/u,
  });
  await expect(thresholds).toHaveCount(10, { timeout: 30_000 });
  const bonuses = page.getByRole('textbox', {
    name: /VIP\d+ (?:bonus rate|收益加成比例)/u,
  });
  const first =
    (await thresholds.first().inputValue()) === '1000.00' ? 1000.25 : 1000;
  const rules = [
    [first, '0.00'],
    [5000, '0.10'],
    [10_000, '0.20'],
    [20_000, '0.30'],
    [35_000, '0.40'],
    [50_000, '0.50'],
    [75_000, '0.60'],
    [100_000, '0.70'],
    [150_000, '0.80'],
    [200_000, '1.00'],
  ] as const;
  for (const [i, [threshold, bonus]] of rules.entries()) {
    await thresholds.nth(i).fill(String(threshold));
    await bonuses.nth(i).fill(bonus);
  }
  const saved = page.waitForResponse((response) =>
    response.url().endsWith('/api/setting/vip-level/update'),
  );
  await page.getByRole('button', { name: /^(Save|保存)$/u }).click();
  const result = await readApiResponse(await saved);
  expect(result.code).toBe(0);
  await page.reload();
  await expect(thresholds).toHaveCount(10, { timeout: 30_000 });
  for (const [i, [threshold, bonus]] of rules.entries()) {
    await expect(thresholds.nth(i)).toHaveValue(threshold.toFixed(2));
    await expect(bonuses.nth(i)).toHaveValue(bonus);
  }
  await expect(page.locator('#__app-loading__')).toBeHidden();
  await expect(page.locator('.el-message:visible')).toHaveCount(0);
  await page.screenshot({
    fullPage: true,
    path: testInfo.outputPath('vip-level-settings.png'),
  });
});

async function selectTimeZone(page: Page, timeZone: string) {
  await page
    .locator('button')
    .filter({
      has: page.locator('.iconify--fluent-mdl2'),
    })
    .click();
  const dialog = page.getByRole('dialog', { name: /Set Timezone|设置时区/ });
  await dialog.getByRole('radio', { name: timeZone, exact: false }).click();
  await dialog.getByRole('button', { name: /^(Confirm|确认)$/ }).click();
  await expect(dialog).toBeHidden();
}

test('Lottery times follow the Admin display timezone for listing, editing and saving', async ({
  page,
}) => {
  test.setTimeout(90_000);
  await loginSuccessfully(page, 'admin', '123456');
  const loadedPaths: string[] = [];
  page.on('load', () => {
    loadedPaths.push(new URL(page.url()).pathname);
  });
  const round: LotteryApi.Detail = {
    id: '99002',
    code: 'TIMEZONE-001',
    startTime: '2026-09-26T23:00:00Z',
    drawTime: '2026-09-27T23:00:00Z',
    settledAt: null,
    progressStatus: 'NOT_STARTED',
    activityStatus: 'DISABLED',
    virtualEntryCount: '0',
    actualEntryCount: '0',
    prizes: Array.from({ length: 10 }, (_, index) => ({
      tier: index + 1,
      slotCount: 1,
      amount: '100.00',
    })),
    winners: [],
  };
  await page.route('**/api/setting/work', (route) =>
    route.fulfill({
      json: {
        code: 0,
        data: { timeZone: 'Africa/Lagos', allowedWeekdays: [] },
      },
    }),
  );
  await page.route('**/api/lottery-admin/page', (route) =>
    route.fulfill({
      json: { code: 0, data: { list: [round], totalCount: 1 } },
    }),
  );
  await page.route('**/api/lottery-admin/info/99002', (route) =>
    route.fulfill({
      json: { code: 0, data: round },
    }),
  );
  await page.route('**/api/lottery-admin/update/99002', (route) =>
    route.fulfill({
      json: { code: 0 },
    }),
  );
  await selectTimeZone(page, 'Asia/Shanghai');
  await page.goto('/lottery/round');
  const row = rowContaining(page, round.code);
  await expect.soft(row).toContainText('2026-09-28 07:00:00');
  await page.getByRole('button', { name: /^(Edit|编辑)$/ }).click();
  const drawer = page.getByRole('dialog').filter({ hasText: /Edit|编辑/ });
  await expect
    .soft(drawer.getByLabel(/Draw time|开奖时间/))
    .toHaveValue('2026-09-28 07:00:00');
  await drawer.getByLabel(/Draw time|开奖时间/).fill('2026-09-28 08:00:00');
  await drawer.getByLabel(/Draw time|开奖时间/).press('Tab');
  const update = page.waitForRequest('**/api/lottery-admin/update/99002');
  await drawer.getByRole('button', { name: /Save changes|保存修改/ }).click();
  const updateRequest = await update;
  expect.soft(updateRequest.postDataJSON()).toMatchObject({
    startTime: round.startTime,
    drawTime: '2026-09-28T00:00:00.000Z',
  });
  await expect(drawer).toBeHidden();
  await selectTimeZone(page, 'Africa/Lagos');
  await expect(row).toContainText('2026-09-28 00:00:00');
  await page.getByRole('button', { name: /^(Edit|编辑)$/ }).click();
  await expect(drawer.getByLabel(/Draw time|开奖时间/)).toHaveValue(
    '2026-09-28 00:00:00',
  );
  expect(loadedPaths).toEqual(['/lottery/round']);
});

test('Lottery administration creates and edits rounds and saves virtual winners', async ({
  page,
}, testInfo) => {
  test.setTimeout(120_000);
  const session = await loginSuccessfully(page, 'admin', '123456');
  const headers = { Authorization: `Bearer ${session.accessToken}` };
  const settingResponse = await page.request.post('/api/setting/work', {
    headers,
    data: {},
  });
  const workSetting = await readApiResponse<{ timeZone: string }>(
    settingResponse,
  );
  expect(workSetting.code).toBe(0);
  const timeZone = workSetting.data.timeZone;
  await selectTimeZone(page, timeZone);
  const code = `LOT-${Date.now()}`;
  const existingResponse = await page.request.post('/api/lottery-admin/page', {
    headers,
    data: { currentPage: 1, pageSize: 1 },
  });
  const existing = await readApiResponse<{ list: { drawTime: string }[] }>(
    existingResponse,
  );
  expect(existing.code).toBe(0);
  const starts = Math.max(
    Date.now() + 86_400_000,
    Date.parse(existing.data.list[0]?.drawTime ?? '1970-01-01T00:00:00Z'),
  );
  await page.goto('/lottery/round');
  await page.getByRole('button', { name: /Create round|创建期次/ }).click();
  let drawer = page
    .getByRole('dialog')
    .filter({ hasText: /Create round|创建期次/ });
  await expect(drawer.getByText(timeZone, { exact: false })).toBeVisible();
  await expect(drawer.getByRole('spinbutton')).toHaveCount(10);
  await drawer
    .getByRole('button', { name: /Cancel|取消/, exact: true })
    .click();
  await expect(drawer).toBeHidden();
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await page.getByRole('button', { name: /Create round|创建期次/ }).click();
  drawer = page
    .getByRole('dialog')
    .filter({ hasText: /Create round|创建期次/ });
  await drawer.getByLabel(/Round code|期次编号/).fill(code);
  const formatter = new Intl.DateTimeFormat('sv-SE', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hourCycle: 'h23',
  });
  const startValue = formatter.format(new Date(starts));
  const drawValue = formatter.format(new Date(starts + 3_600_000));
  await drawer.getByLabel(/Start time|开始时间/).fill(startValue);
  await drawer.getByLabel(/Start time|开始时间/).press('Tab');
  await drawer.getByLabel(/Draw time|开奖时间/).fill(drawValue);
  await drawer.getByLabel(/Draw time|开奖时间/).press('Tab');
  await drawer.getByLabel(/Virtual entry count|虚拟参与次数/).fill('25');
  const amounts = drawer.getByLabel(/^\d+ · (Prize|奖金)$/);
  for (let index = 0; index < 10; index++)
    await amounts.nth(index).fill('100.00');
  await drawer.getByRole('spinbutton').first().fill('');
  await drawer.getByRole('spinbutton').first().press('Tab');
  await expect(
    drawer.getByText(
      /Enter a whole number of at least 1|请填写至少为 1 的整数/,
    ),
  ).toBeVisible();
  await expect(drawer.getByText(/Invalid input: expected number/)).toHaveCount(
    0,
  );
  await expect(drawer.getByText(/NGN/)).toHaveCount(0);
  const countError = drawer.getByText(
    /Enter a whole number of at least 1|请填写至少为 1 的整数/,
  );
  for (const width of [1280, 390]) {
    await page.setViewportSize({ width, height: 900 });
    const errorBox = await countError.boundingBox();
    const nextRowBox = await drawer
      .getByRole('spinbutton')
      .nth(1)
      .boundingBox();
    expect(errorBox).not.toBeNull();
    expect(nextRowBox).not.toBeNull();
    if (!errorBox || !nextRowBox)
      throw new Error('Prize error row is not measurable');
    expect(errorBox.y + errorBox.height).toBeLessThanOrEqual(nextRowBox.y);
    expect(
      await drawer.evaluate(
        (element) => element.scrollWidth <= element.clientWidth,
      ),
    ).toBe(true);
    await page.screenshot({
      path: testInfo.outputPath(`lottery-form-error-${width}.png`),
      fullPage: true,
    });
  }
  await page.setViewportSize({ width: 1280, height: 900 });
  await drawer.getByRole('spinbutton').first().fill('2');
  await amounts.first().fill('-1');
  await amounts.first().press('Tab');
  await expect(
    drawer.getByText(/amount greater than 0|大于\s*0/, { exact: false }),
  ).toBeVisible();
  await amounts.first().fill('100.00');
  await amounts.first().press('Tab');
  await expect(drawer.getByText(/amount greater than 0|大于\s*0/)).toBeHidden();
  await drawer
    .getByRole('heading', { name: /Basic information|基本信息/ })
    .scrollIntoViewIfNeeded();
  await page.screenshot({
    path: testInfo.outputPath('lottery-form-desktop.png'),
    fullPage: true,
  });
  const createResponse = page.waitForResponse((response) =>
    response.url().endsWith('/api/lottery-admin/create'),
  );
  await drawer
    .getByRole('button', { name: /Create round|创建期次/, exact: true })
    .click();
  const round = await readApiResponse<string>(await createResponse);
  expect(round.code).toBe(0);
  await expect(drawer).toBeHidden();
  await page.getByLabel(/Round code|期次编号/).fill(code);
  const row = page
    .locator('.vxe-body--row')
    .filter({ has: page.getByText(code, { exact: true }) });
  await expect(row).toBeVisible();
  await expect(page.getByRole('button', { name: /Edit|编辑/ })).toHaveCount(1);
  await page.getByRole('button', { name: /Edit|编辑/ }).click();
  drawer = page.getByRole('dialog').filter({ hasText: /Edit|编辑/ });
  await expect(drawer.getByLabel(/Start time|开始时间/)).toHaveValue(
    startValue,
  );
  await expect(drawer.getByLabel(/Draw time|开奖时间/)).toHaveValue(drawValue);
  await expect(drawer.getByRole('spinbutton').first()).toHaveValue('2');
  await expect(drawer.getByLabel(/^\d+ · (Prize|奖金)$/).first()).toHaveValue(
    '100.00',
  );
  await drawer.getByRole('spinbutton').first().fill('3');
  await drawer
    .getByLabel(/^\d+ · (Prize|奖金)$/)
    .first()
    .fill('250.50');
  await drawer.getByLabel(/Virtual entry count|虚拟参与次数/).fill('75');
  await page.screenshot({
    path: testInfo.outputPath('lottery-edit-desktop.png'),
    fullPage: true,
  });
  const updateResponse = page.waitForResponse((response) =>
    response.url().endsWith(`/api/lottery-admin/update/${round.data}`),
  );
  await drawer.getByRole('button', { name: /Save changes|保存修改/ }).click();
  const updated = await readApiResponse(await updateResponse);
  expect(updated.code).toBe(0);
  await expect(drawer).toBeHidden();
  await expect(row).toContainText('75');
  await page.getByRole('button', { name: /Winners|中奖名单/ }).click();
  drawer = page.getByRole('dialog').filter({ hasText: /Winners|中奖名单/ });
  await expect(drawer.getByRole('tab')).toHaveCount(10);
  await expect(page.locator('.el-message')).toHaveCount(0);
  await page.screenshot({
    path: testInfo.outputPath('lottery-winners-empty.png'),
    fullPage: true,
  });
  await drawer
    .getByRole('radio', { name: /Virtual winner|虚拟中奖人/ })
    .press('Space');
  await expect(
    drawer.getByRole('radio', { name: /Virtual winner|虚拟中奖人/ }),
  ).toBeChecked();
  await drawer.getByRole('button', { name: /Add winner|添加中奖人/ }).click();
  await expect(
    drawer.getByText(/No winners yet|暂无中奖人/).filter({ visible: true }),
  ).toBeVisible();
  await drawer.getByLabel(/Phone number|手机号/).fill('8001234567');
  await drawer.getByRole('button', { name: /Add winner|添加中奖人/ }).click();
  await expect(
    drawer.getByText('+234 8001234567', { exact: true }),
  ).toBeVisible();
  await expect(drawer.getByLabel(/Phone number|手机号/)).toHaveValue('');
  await expect(
    drawer.getByText(
      /Enter a phone number with 1–15 digits|请输入 1–15 位数字手机号/,
    ),
  ).toBeHidden();
  await expect(
    drawer.getByText(/Generated on save|保存后生成/).filter({ visible: true }),
  ).toBeVisible();
  await drawer.getByRole('tab', { name: /^2\s/ }).click();
  await expect(
    drawer.getByText('+234 8001234567', { exact: true }),
  ).toBeHidden();
  await expect(
    drawer.getByRole('heading', {
      name: /Add winner|添加中奖人/,
    }),
  ).toBeVisible();
  await drawer.getByLabel(/Phone number|手机号/).fill('8007654321');
  await drawer
    .getByRole('button', { name: /Add winner|添加中奖人/, exact: true })
    .click();
  await expect(drawer.getByRole('tab', { name: /^2\s/ })).toContainText('1/1');
  await expect(
    drawer.getByRole('button', { name: /Add winner|添加中奖人/, exact: true }),
  ).toBeHidden();
  await drawer
    .getByRole('button', { name: /Remove.*8007654321|移除.*8007654321/ })
    .click();
  await expect(drawer.getByRole('tab', { name: /^2\s/ })).toContainText('0/1');
  await expect(
    drawer.getByRole('radio', { name: /Virtual winner|虚拟中奖人/ }),
  ).toBeChecked();
  await expect(
    drawer.getByRole('button', { name: /Add winner|添加中奖人/, exact: true }),
  ).toBeVisible();
  await drawer.getByRole('tab', { name: /^1\s/ }).click();
  await expect(
    drawer
      .getByText('+234 8001234567', { exact: true })
      .filter({ visible: true }),
  ).toBeVisible();
  for (const width of [1280, 768, 390]) {
    await page.setViewportSize({ width, height: 900 });
    expect(
      await drawer.evaluate(
        (element) => element.scrollWidth <= element.clientWidth,
      ),
    ).toBe(true);
    const dialCodeBounds = await drawer
      .locator('.el-select')
      .filter({ has: page.getByLabel(/Country code|国家码/) })
      .boundingBox();
    const phoneBounds = await drawer
      .locator('.el-input')
      .filter({ has: page.getByLabel(/Phone number|手机号/) })
      .boundingBox();
    if (!dialCodeBounds || !phoneBounds)
      throw new Error('Phone inputs are not visible');
    expect(Math.abs(dialCodeBounds.y - phoneBounds.y)).toBeLessThan(2);
    expect(dialCodeBounds.x + dialCodeBounds.width).toBeLessThan(phoneBounds.x);
    const numberCell = drawer
      .getByText(/Generated on save|保存后生成/)
      .filter({ visible: true });
    const numberBounds = await numberCell.boundingBox();
    const drawerBounds = await drawer.boundingBox();
    if (!numberBounds || !drawerBounds)
      throw new Error('Winner number is not visible');
    expect(numberBounds.x + numberBounds.width).toBeLessThanOrEqual(
      drawerBounds.x + drawerBounds.width,
    );
    const addBounds = await drawer
      .getByRole('button', { name: /Add winner|添加中奖人/, exact: true })
      .boundingBox();
    if (!addBounds) throw new Error('Add winner is not visible');
    if (width >= 768)
      expect(addBounds.x + addBounds.width).toBeLessThan(numberBounds.x);
    else expect(addBounds.y + addBounds.height).toBeLessThan(numberBounds.y);
    await page.screenshot({
      path: testInfo.outputPath(`lottery-winners-${width}.png`),
      animations: 'disabled',
      fullPage: true,
    });
  }
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.screenshot({
    path: testInfo.outputPath('lottery-admin-winners.png'),
    fullPage: true,
  });
  const saveResponse = page.waitForResponse((response) =>
    response.url().endsWith(`/api/lottery-admin/winners/${round.data}`),
  );
  await drawer
    .getByRole('button', { name: /Save winners|保存中奖名单/ })
    .click();
  const saved = await readApiResponse(await saveResponse);
  expect(saved.code).toBe(0);
  await expect(drawer).toBeHidden();
  const info = await page.request.post(
    `/api/lottery-admin/info/${round.data}`,
    { headers, data: {} },
  );
  const detail = await readApiResponse<{
    actualEntryCount: string;
    drawTime: string;
    prizes: LotteryApi.Prize[];
    startTime: string;
    winners: { number: string; phone: string }[];
  }>(info);
  expect(Date.parse(detail.data.startTime)).toBe(
    Math.floor(starts / 1000) * 1000,
  );
  expect(Date.parse(detail.data.drawTime)).toBe(
    Math.floor((starts + 3_600_000) / 1000) * 1000,
  );
  await expect(row).toContainText(startValue);
  await expect(row).toContainText(drawValue);
  expect(detail.data.prizes[0]).toEqual({
    tier: 1,
    slotCount: 3,
    amount: '250.50',
  });
  expect(detail.data.actualEntryCount).toBe('0');
  expect(detail.data.winners).toHaveLength(1);
  expect(detail.data.winners[0]?.phone).toBe('8001234567');
  expect(detail.data.winners[0]?.number).toMatch(
    /^(?=.*[A-Z])(?=.*[0-9])[A-Z0-9]{6}$/u,
  );
  const activitySwitch = page.getByRole('switch', {
    name: /Activity|活动状态/,
  });
  await expect(activitySwitch).toHaveAttribute('aria-checked', 'false');
  await page.locator('.el-switch').filter({ has: activitySwitch }).click();
  await page
    .getByRole('dialog')
    .filter({ hasText: /Scheduled progress|定时任务/ })
    .getByRole('button', { name: /Cancel|取消/, exact: true })
    .click();
  await expect(activitySwitch).toHaveAttribute('aria-checked', 'false');
  for (const action of ['Enable', 'Disable'] as const) {
    await page.locator('.el-switch').filter({ has: activitySwitch }).click();
    const confirmation = page.getByRole('dialog').filter({
      hasText: /scheduled times|原时间|settlement will pause|结算将暂停/,
    });
    const response = page.waitForResponse((response) =>
      response
        .url()
        .endsWith(`/api/lottery-admin/${action.toLowerCase()}/${round.data}`),
    );
    await confirmation
      .getByRole('button', { name: /Confirm|OK|确定|确认/, exact: true })
      .click();
    const activityResult = await readApiResponse(await response);
    expect(activityResult.code).toBe(0);
    await expect(activitySwitch).toHaveAttribute(
      'aria-checked',
      String(action === 'Enable'),
    );
  }
  await page.getByRole('button', { name: /^(Copy|复制)$/ }).click();
  const copyDrawer = page
    .getByRole('dialog')
    .filter({ hasText: /Copy round|复制期次/ });
  await expect(copyDrawer.getByLabel(/Round code|期次编号/)).toHaveValue('');
  await expect(copyDrawer.getByLabel(/Start time|开始时间/)).toHaveValue('');
  await expect(copyDrawer.getByLabel(/Draw time|开奖时间/)).toHaveValue('');
  await expect(copyDrawer.getByRole('spinbutton').first()).toHaveValue('3');
  await expect(
    copyDrawer.getByLabel(/^\d+ · (Prize|奖金)$/).first(),
  ).toHaveValue('250.50');
  await expect(
    copyDrawer.getByLabel(/Virtual entry count|虚拟参与次数/),
  ).toHaveValue('75');
  await copyDrawer.getByLabel(/Round code|期次编号/).fill(`00-${code}`);
  await copyDrawer
    .getByLabel(/Start time|开始时间/)
    .fill(formatter.format(new Date(starts + 7_200_000)));
  await copyDrawer.getByLabel(/Start time|开始时间/).press('Tab');
  await copyDrawer
    .getByLabel(/Draw time|开奖时间/)
    .fill(formatter.format(new Date(starts + 10_800_000)));
  await copyDrawer.getByLabel(/Draw time|开奖时间/).press('Tab');
  const copyResponse = page.waitForResponse((response) =>
    response.url().endsWith('/api/lottery-admin/create'),
  );
  await copyDrawer
    .getByRole('button', { name: /Create round|创建期次/, exact: true })
    .click();
  const copied = await readApiResponse<string>(await copyResponse);
  expect(copied.code).toBe(0);
  expect(copied.data).not.toBe(round.data);
  const copyInfo = await readApiResponse<LotteryApi.Detail>(
    await page.request.post(`/api/lottery-admin/info/${copied.data}`, {
      headers,
      data: {},
    }),
  );
  expect(copyInfo.data).toMatchObject({
    code: `00-${code}`,
    activityStatus: 'DISABLED',
    progressStatus: 'NOT_STARTED',
    actualEntryCount: '0',
    virtualEntryCount: '75',
    winners: [],
    prizes: detail.data.prizes,
  });
  const sourceInfo = await readApiResponse<LotteryApi.Detail>(
    await page.request.post(`/api/lottery-admin/info/${round.data}`, {
      headers,
      data: {},
    }),
  );
  expect(sourceInfo.data.code).toBe(code);
  expect(sourceInfo.data.winners).toEqual(detail.data.winners);
  await page
    .getByRole('combobox', { name: /Activity status|活动状态/, exact: true })
    .press('ArrowDown');
  await page.getByRole('option', { name: /Enabled|启用/, exact: true }).click();
  await expect(row).toHaveCount(0);
  await page.getByRole('button', { name: /Reset|重置/, exact: true }).click();
  await expect(row).toBeVisible();
  await page.screenshot({
    path: testInfo.outputPath('lottery-admin.png'),
    fullPage: true,
  });
});

test('Lottery winner selection follows the selected customer and locks only after settlement', async ({
  page,
}, testInfo) => {
  await loginSuccessfully(page, 'admin', '123456');
  await page
    .locator('button')
    .filter({ has: page.locator('.lucide-languages') })
    .press('Enter');
  await page
    .getByRole('menuitem', { name: 'English', exact: true })
    .press('Enter');
  const now = Date.now();
  const drawTime = new Date(now + 60_000).toISOString();
  const round = {
    id: '99001',
    code: 'FIXTURE-001',
    startTime: new Date(now - 60_000).toISOString(),
    drawTime,
    progressStatus: 'IN_PROGRESS',
    activityStatus: 'ENABLED',
    virtualEntryCount: '0',
    actualEntryCount: '3',
    settledAt: null,
    prizes: Array.from({ length: 10 }, (_, index) => ({
      tier: index + 1,
      slotCount: 2,
      amount: '100.00',
    })),
    winners: [],
  };
  const participants = [
    {
      customerId: '101',
      dialCode: '234',
      phone: '8000000101',
      entryCount: '2',
    },
    {
      customerId: '102',
      dialCode: '234',
      phone: '8000000102',
      entryCount: '1',
    },
  ];
  await page.route('**/api/lottery-admin/page', (route) =>
    route.fulfill({
      json: { code: 0, data: { list: [round], totalCount: 1 } },
    }),
  );
  await page.route('**/api/lottery-admin/info/99001', (route) =>
    route.fulfill({ json: { code: 0, data: round } }),
  );
  await page.route('**/api/lottery-admin/participants/99001', (route) =>
    route.fulfill({
      json: { code: 0, data: { list: participants, totalCount: 2 } },
    }),
  );
  await page.route('**/api/lottery-admin/numbers/99001', (route) => {
    const { customerId } = route.request().postDataJSON() as {
      customerId: string;
    };
    const list = (customerId === '101' ? ['0A1B2C', 'D4E5F6'] : ['G7H8J9']).map(
      (number) => ({ number }),
    );
    return route.fulfill({
      json: { code: 0, data: { list, totalCount: list.length } },
    });
  });
  await page.goto('/lottery/round');
  await page.getByRole('button', { name: 'light', exact: true }).click();
  await expect(page.locator('html')).not.toHaveClass(/\bdark\b/);
  await page.getByRole('button', { name: /^(Winners|中奖名单)$/ }).click();
  let drawer = page.getByRole('dialog').filter({ hasText: /Winners|中奖名单/ });
  const customerSearch = drawer.getByLabel(/Participating customer|参与客户/);
  await customerSearch.fill('800');
  await customerSearch.fill('');
  await customerSearch.press('Tab');
  await expect(drawer).not.toContainText('[object InputEvent]');
  await expect(drawer.getByLabel(/Lottery number|抽奖号码/)).toBeDisabled();
  await customerSearch.click();
  await page
    .getByRole('option', { name: '+234 8000000101', exact: true })
    .click();
  await drawer.getByLabel(/Lottery number|抽奖号码/).press('ArrowDown');
  await page.getByRole('option', { name: '0A1B2C', exact: true }).click();
  await customerSearch.fill('8000000102');
  await customerSearch.fill('');
  await customerSearch.press('Tab');
  await expect(drawer).not.toContainText('[object InputEvent]');
  await expect(
    drawer.getByText('+234 8000000101', { exact: true }),
  ).toBeVisible();
  await expect(drawer.getByText('0A1B2C', { exact: true })).toBeVisible();
  await drawer.getByRole('button', { name: /Add winner|添加中奖人/ }).click();
  await expect(
    drawer
      .getByRole('row')
      .filter({ hasText: '8000000101' })
      .filter({ visible: true }),
  ).toContainText('0A1B2C');
  await page.screenshot({
    path: testInfo.outputPath('lottery-winners-customer-english.png'),
    fullPage: true,
  });
  await drawer.getByLabel(/Participating customer|参与客户/).click();
  await page
    .getByRole('option', { name: '+234 8000000102', exact: true })
    .click();
  await drawer.getByLabel(/Lottery number|抽奖号码/).press('ArrowDown');
  await expect(
    page.getByRole('option', { name: '0A1B2C', exact: true }),
  ).toHaveCount(0);
  await page.getByRole('option', { name: 'G7H8J9', exact: true }).click();
  await drawer.getByRole('button', { name: /Add winner|添加中奖人/ }).click();
  await expect(
    drawer
      .getByRole('row')
      .filter({ hasText: '8000000102' })
      .filter({ visible: true }),
  ).toContainText('G7H8J9');
  await expect(drawer.getByRole('tab', { name: /^1\s/ })).toContainText('2/2');
  await expect(
    drawer.getByRole('button', { name: /Add winner|添加中奖人/ }),
  ).toBeHidden();
  await expect(
    drawer.getByRole('status').filter({ visible: true }),
  ).toContainText(/All slots are filled|名额已满/);
  await page.screenshot({
    path: testInfo.outputPath('lottery-customer-winners.png'),
    fullPage: true,
  });
  await drawer
    .getByRole('button', { name: /Cancel|取消/, exact: true })
    .click();
  await page
    .getByRole('button', { name: /Discard|放弃修改/, exact: true })
    .click();
  await expect(drawer).toBeHidden();
  await page.clock.install({ time: now });
  await page.getByRole('button', { name: /Edit|编辑/ }).click();
  drawer = page.getByRole('dialog').filter({ hasText: /Edit|编辑/ });
  await expect(drawer.getByLabel(/Start time|开始时间/)).toBeDisabled();
  await expect(drawer.getByRole('spinbutton').first()).toBeEnabled();
  await page.clock.fastForward(61_000);
  await expect(drawer.getByRole('spinbutton').first()).toBeEnabled();
  await expect(drawer.getByLabel(/^\d+ · (Prize|奖金)$/).first()).toBeEnabled();
  await drawer
    .getByRole('button', { name: /Cancel|取消/, exact: true })
    .click();
  await expect(drawer).toBeHidden();
  await page.getByRole('button', { name: /^(Winners|中奖名单)$/ }).click();
  drawer = page.getByRole('dialog');
  await expect(
    drawer.getByRole('button', { name: /Add winner|添加中奖人/, exact: true }),
  ).toBeEnabled();
  await expect(
    drawer.getByRole('button', { name: /Save winners|保存中奖名单/ }),
  ).toBeVisible();
  await drawer
    .getByRole('button', { name: /Cancel|取消/, exact: true })
    .click();
  await expect(drawer).toBeHidden();

  round.progressStatus = 'SETTLED';
  await page.getByRole('button', { name: /^(Winners|中奖名单)$/ }).click();
  drawer = page.getByRole('dialog');
  await expect(
    drawer.getByRole('button', { name: /Add winner|添加中奖人/, exact: true }),
  ).toHaveCount(0);
  await expect(
    drawer.getByRole('button', { name: /Save winners|保存中奖名单/ }),
  ).toHaveCount(0);
  await drawer
    .getByRole('button', { name: /Cancel|取消/, exact: true })
    .click();
  await expect(drawer).toBeHidden();
  await page.getByRole('button', { name: /Edit|编辑/, exact: true }).click();
  drawer = page.getByRole('dialog');
  await expect(drawer.getByRole('spinbutton').first()).toBeDisabled();
  await expect(
    drawer.getByLabel(/^\d+ · (Prize|奖金)$/).first(),
  ).toBeDisabled();
  await expect(
    drawer.getByRole('button', { name: /Save changes|保存修改/ }),
  ).toHaveCount(0);
  await page.screenshot({
    path: testInfo.outputPath('lottery-edit-locked.png'),
    fullPage: true,
  });
});

test('statistics overview renders the complete acquisition metrics', async ({
  page,
}) => {
  const overviewResponse = page.waitForResponse(
    (response) =>
      response.request().method() === 'POST' &&
      response.url().endsWith('/api/statistics/overview'),
  );
  await loginSuccessfully(page, 'admin', '123456');
  await overviewResponse;
  const cards = page.locator('.statistics-dashboard__metric-card');
  await expect(cards).toHaveCount(12);
  await expect(
    page
      .locator('.statistics-dashboard__metrics')
      .getByText(/Direct registration customers|直属注册客户数/),
  ).toBeVisible();
  await expect(
    page
      .locator('.statistics-dashboard__metrics')
      .getByText(/Direct ever-deposited customers|直属充值客户数/),
  ).toBeVisible();

  const overviewLayout = await page
    .locator('.statistics-dashboard__metrics')
    .evaluate((element) => {
      const cardBoxes = [
        ...element.querySelectorAll('.statistics-dashboard__metric-card'),
      ].map((card) => card.getBoundingClientRect());
      const iconBox = element
        .querySelector('.statistics-dashboard__metric-icon')
        ?.getBoundingClientRect();
      if (!iconBox) throw new Error('Metric icon is missing');
      return {
        columns: new Set(cardBoxes.map((box) => Math.round(box.left))).size,
        iconSize: iconBox.width,
        rows: new Set(cardBoxes.map((box) => Math.round(box.top))).size,
      };
    });
  expect(overviewLayout).toMatchObject({ columns: 4, rows: 3 });
  expect(overviewLayout.iconSize).toBeLessThanOrEqual(32);
  const rangeCards = page.locator('.statistics-dashboard__range-card');
  await expect(rangeCards).toHaveCount(10);
  const rangeLayout = await rangeCards.evaluateAll((elements) => {
    const boxes = elements.map((e) => e.getBoundingClientRect());
    return {
      columns: new Set(boxes.map((b) => Math.round(b.left))).size,
      rows: new Set(boxes.map((b) => Math.round(b.top))).size,
    };
  });
  expect(rangeLayout).toEqual({ columns: 5, rows: 2 });
  await expect(
    page.locator('.statistics-dashboard__charts canvas').first(),
  ).toBeVisible();
  await page.screenshot({
    path: test.info().outputPath('statistics-range.png'),
    fullPage: true,
  });

  const numberRightInset = await cards
    .first()
    .locator('.statistics-dashboard__metric-value-number')
    .evaluate((element) => {
      const text = element.firstChild;
      if (!(text instanceof Text) || text.length === 0) {
        throw new Error('Metric value has no text');
      }
      const lastCharacter = document.createRange();
      lastCharacter.setStart(text, text.length - 1);
      lastCharacter.setEnd(text, text.length);
      return (
        element.getBoundingClientRect().right -
        lastCharacter.getBoundingClientRect().right
      );
    });
  expect(numberRightInset).toBeGreaterThanOrEqual(1);
});

test('withdrawal batch approval selects eligible rows before confirmation', async ({
  page,
}) => {
  await loginSuccessfully(page, 'admin', '123456');
  const approvedIds = new Set<string>();
  const withdrawal = (id: string, phone: string, status: string) => ({
    accountHolder: `Customer ${id}`,
    accountNumber: `000000000${id}`,
    amount: '1000.00',
    bankName: 'E2E Bank',
    createTime: '2026-09-09T00:00:00Z',
    customerId: id,
    dialCode: '234',
    errorMsg: null,
    fee: '10.00',
    id,
    netAmount: '990.00',
    nickname: `Customer ${id}`,
    paidTime: null,
    paymentBankId: '1',
    paymentChannelId: null,
    phone,
    provider: null,
    providerChannelCode: null,
    rejectionReason: null,
    remark: null,
    reviewTime: null,
    status,
    terminationReason: null,
    transferChannelAvailable: true,
    transactionNo: `PT-${id}-202609090000000000`,
  });
  await page.route('**/api/withdrawal-admin/page', async (route) => {
    const request = route.request().postDataJSON() as { currentPage?: number };
    const list =
      request.currentPage === 2
        ? [withdrawal('201', '8000000201', 'PENDING')]
        : [
            withdrawal(
              '101',
              '8000000101',
              approvedIds.has('101') ? 'APPROVED' : 'PENDING',
            ),
            withdrawal('102', '8000000102', 'APPROVED'),
            withdrawal('103', '8000000103', 'REJECTED'),
          ];
    await route.fulfill({
      contentType: 'application/json',
      json: {
        code: 0,
        data: {
          list,
          totalCount: 21,
        },
      },
    });
  });
  await page.route('**/api/withdrawal-admin/approve/*', async (route) => {
    approvedIds.add(route.request().url().split('/').at(-1) ?? '');
    await route.fulfill({
      contentType: 'application/json',
      json: { code: 0, data: null },
    });
  });
  await page.route('**/api/withdrawal-admin/info/*', async (route) => {
    const id = route.request().url().split('/').at(-1) ?? '';
    await route.fulfill({
      contentType: 'application/json',
      json: {
        code: 0,
        data: withdrawal(id, `8000000${id}`, 'APPROVED'),
      },
    });
  });
  const withdrawalsResponse = page.waitForResponse(
    (response) =>
      response.request().method() === 'POST' &&
      response.url().endsWith('/api/withdrawal-admin/page'),
  );
  await page.goto('/customer/withdrawal');
  await withdrawalsResponse;
  const row = rowContaining(page, '8000000101').first();
  await expect(row).toContainText(/Pending|待审核/);
  const normalModeLayout = await row.evaluate((element) => {
    const cells = [
      ...element.querySelectorAll<HTMLElement>('.vxe-body--column'),
    ];
    const textBox = (cell: HTMLElement) => {
      const content = cell.querySelector('.vxe-cell');
      if (!content) throw new Error('VXE cell content is missing');
      const range = document.createRange();
      range.selectNodeContents(content);
      const box = range.getBoundingClientRect();
      return { left: box.left, right: box.right };
    };
    const idCell = cells[1];
    const transactionCell = cells[2];
    if (!idCell || !transactionCell) {
      throw new Error('Withdrawal identity columns are missing');
    }
    return {
      dataColumnWidths: cells
        .slice(1)
        .map((cell) => cell.getBoundingClientRect().width),
      id: textBox(idCell),
      transaction: textBox(transactionCell),
    };
  });
  expect(Math.min(...normalModeLayout.dataColumnWidths)).toBeGreaterThan(0);
  expect(normalModeLayout.transaction.left).toBeGreaterThanOrEqual(
    normalModeLayout.id.right,
  );
  const fixedActionWidth = await page
    .locator('.vxe-table--fixed-right-wrapper .vxe-body--column')
    .first()
    .evaluate((element) => element.getBoundingClientRect().width);
  expect(fixedActionWidth).toBeGreaterThan(0);
  const batchEntryStyles = await page
    .locator('.vxe-grid--toolbar-wrapper')
    .getByRole('button', { name: /Batch|批量/u })
    .evaluateAll((buttons) =>
      buttons.map((button) => {
        const style = getComputedStyle(button);
        const shadow = style.boxShadow;
        if (shadow === 'none') {
          return { color: style.color, shadowIsTransparent: true };
        }
        const alphaValues = [
          ...shadow.matchAll(/rgba\([^)]*,\s*([\d.]+)\)/gu),
        ].map((match) => Number(match[1]));
        return {
          color: style.color,
          shadowIsTransparent:
            alphaValues.length > 0 && alphaValues.every((alpha) => alpha === 0),
        };
      }),
    );
  expect(
    batchEntryStyles.map(({ shadowIsTransparent }) => shadowIsTransparent),
  ).toEqual([true, true, true]);
  expect(new Set(batchEntryStyles.map(({ color }) => color)).size).toBe(3);
  await page.getByRole('button', { name: /Batch approve|批量通过/ }).click();
  const batchToolbar = page.locator('.withdrawal-list__batch-toolbar');
  const nextButton = batchToolbar.getByRole('button', {
    name: /^(Next|下一步)$/u,
  });
  const cancelButton = batchToolbar.getByRole('button', {
    name: /^(Cancel|取消)$/u,
  });
  await expect(
    batchToolbar.locator('.withdrawal-list__batch-selected'),
  ).toHaveCSS('font-weight', '500');
  const [nextBox, cancelBox] = await Promise.all([
    nextButton.boundingBox(),
    cancelButton.boundingBox(),
  ]);
  expect(nextBox?.height).toBe(cancelBox?.height);
  await expect(
    rowContaining(page, '8000000102').first().locator('.vxe-cell--checkbox'),
  ).toHaveClass(/is--disabled/u);
  await expect(
    rowContaining(page, '8000000103').first().locator('.vxe-cell--checkbox'),
  ).toHaveClass(/is--disabled/u);
  const checkbox = row.locator('.vxe-cell--checkbox');
  await expect(checkbox).not.toHaveClass(/is--disabled/u);
  await checkbox.click();
  await expect(page.getByText(/1 selected|已选 1 笔/)).toBeVisible();
  await page.locator('.vxe-pager--next-btn').click();
  const secondPageRow = rowContaining(page, '8000000201').first();
  await expect(secondPageRow).toContainText(/Pending|待审核/);
  await expect(page.getByText(/1 selected|已选 1 笔/)).toBeVisible();
  await secondPageRow.locator('.vxe-cell--checkbox').click();
  await expect(page.getByText(/2 selected|已选 2 笔/)).toBeVisible();
  await page.getByRole('button', { name: /Next|下一步/ }).click();
  const drawer = page.getByRole('dialog').filter({
    hasText: /Confirm batch approval|确认批量通过/,
  });
  await drawer
    .getByRole('button', { name: /Confirm approval \(2\)|确认通过（2）/ })
    .click();
  const resultDrawer = page.getByRole('dialog').filter({
    hasText: /Batch operation results|批量操作结果/,
  });
  await expect(resultDrawer).toContainText(/Approved|已批准/);
  await expect.poll(() => approvedIds.size).toBe(2);
  const statusPairs = resultDrawer.locator('.withdrawal-batch__statuses');
  await expect(statusPairs).toHaveCount(2);
  for (const pair of await statusPairs.all()) {
    const tags = pair.locator('.el-tag');
    await expect(tags.first()).toHaveText(/Pending|待审核/);
    await expect(tags.last()).toHaveText(/Approved|已批准/);
    const previous = await tags.first().boundingBox();
    const current = await tags.last().boundingBox();
    if (!previous || !current)
      throw new Error('Withdrawal statuses are not measurable');
    expect(current.x).toBeGreaterThan(previous.x + previous.width);
    expect(current.y).toBe(previous.y);
  }
  await expect(resultDrawer.locator('.withdrawal-batch__results')).toHaveCount(
    0,
  );
  await resultDrawer.screenshot({
    path: test.info().outputPath('batch-inline-results.png'),
  });
});

function batchTransferWithdrawal(
  id: string,
  transferChannelAvailable = true,
): FinanceApi.Withdrawal {
  return {
    accountHolder: `Batch Customer ${id}`,
    accountNumber: `0000000${id}`,
    amount: '1000.00',
    bankName: `Batch Bank ${id}`,
    channelTitle: null,
    createTime: '2026-10-13T09:00:00Z',
    customerId: id,
    dialCode: '234',
    errorMsg: null,
    fee: '10.00',
    id,
    netAmount: '990.00',
    nickname: `Batch Customer ${id}`,
    paidTime: null,
    paymentBankId: id,
    paymentChannelId: null,
    phone: `8000000${id}`,
    provider: null,
    providerChannelCode: null,
    recipientDialCode: '234',
    recipientPhone: `8000000${id}`,
    rejectionReason: null,
    remark: null,
    reviewTime: '2026-10-13T09:10:00Z',
    status: 'APPROVED',
    terminationReason: null,
    transactionNo: null,
    transferChannelAvailable,
  };
}

async function openTransferBatch(
  page: Page,
  {
    withdrawals,
    unavailableIds = [],
    queryFailedIds = [],
    initiationFailedIds = [],
  }: {
    initiationFailedIds?: string[];
    queryFailedIds?: string[];
    unavailableIds?: string[];
    withdrawals: FinanceApi.Withdrawal[];
  },
) {
  const initiatedIds: string[] = [];
  const acceptedIds = new Set<string>();
  await page.route('**/api/withdrawal-admin/page', (route) =>
    route.fulfill({
      json: {
        code: 0,
        data: { list: withdrawals, totalCount: withdrawals.length },
      },
    }),
  );
  await page.route('**/api/withdrawal-admin/transfer-channels/*', (route) => {
    const id = route.request().url().split('/').at(-1);
    return route.fulfill({
      json: queryFailedIds.includes(id ?? '')
        ? { code: 10_002, message: 'Withdrawal state has changed.', data: null }
        : {
            code: 0,
            data: unavailableIds.includes(id ?? '')
              ? []
              : [
                  {
                    id: '5',
                    title: 'Batch test channel',
                    provider: 'nekpay',
                    providerChannelCode: '520',
                  },
                ],
          },
    });
  });
  await page.route('**/api/withdrawal-admin/initiate-transfer/*', (route) => {
    const id = route.request().url().split('/').at(-1);
    if (!id) throw new Error('Withdrawal identity is missing');
    expect(route.request().postDataJSON()).toEqual({ paymentChannelId: '5' });
    initiatedIds.push(id);
    const failed = initiationFailedIds.includes(id);
    if (!failed) acceptedIds.add(id);
    return route.fulfill({
      json: failed
        ? {
            code: 10_002,
            message: 'Payment channel is unavailable.',
            data: null,
          }
        : {
            code: 0,
            data: {
              transactionNo: `PT-BATCH-${id}`,
              providerTransactionNo: `PROVIDER-${id}`,
            },
          },
    });
  });
  await page.route('**/api/withdrawal-admin/info/*', (route) => {
    const id = route.request().url().split('/').at(-1);
    const withdrawal = withdrawals.find((row) => row.id === id);
    if (!withdrawal) throw new Error('Withdrawal fixture is missing');
    return route.fulfill({
      json: {
        code: 0,
        data: {
          ...withdrawal,
          status: acceptedIds.has(withdrawal.id)
            ? 'TRANSFERRING'
            : withdrawal.status,
        },
      },
    });
  });
  await page.goto('/customer/withdrawal');
  await expect(
    page.locator('.vxe-table--main-wrapper .vxe-body--row'),
  ).toHaveCount(withdrawals.length);
  await page
    .getByRole('button', { name: /Batch initiate transfers|批量发起打款/ })
    .click();
  return initiatedIds;
}

async function confirmTransferSelection(page: Page) {
  const selectAll = page
    .locator('.vxe-table--main-wrapper .vxe-header--column')
    .first()
    .locator('.vxe-cell--checkbox');
  await selectAll.click();
  await expect(selectAll).toBeVisible();
  await page
    .locator('.withdrawal-list__batch-toolbar')
    .getByRole('button', { name: /^(Next|下一步)$/u })
    .click();
  const drawer = page
    .getByRole('dialog')
    .filter({ has: page.locator('.withdrawal-batch__items') });
  await expect(drawer.locator('.withdrawal-batch__items')).toHaveAttribute(
    'aria-busy',
    'false',
  );
  return drawer;
}

test('withdrawal transfer batch prevents selecting banks without channels', async ({
  page,
}) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await loginSuccessfully(page, 'admin', '123456');
  await openTransferBatch(page, {
    withdrawals: [
      batchTransferWithdrawal('401'),
      batchTransferWithdrawal('402', false),
    ],
  });
  const selectionColumn = page.locator(
    '.vxe-table--main-wrapper .vxe-header--column.col--checkbox',
  );
  await expect(selectionColumn).toBeVisible();
  await page
    .locator('.withdrawal-list__batch-toolbar')
    .getByRole('button', { name: /^(Cancel|取消)$/u })
    .click();
  await expect(selectionColumn).toHaveCount(0);
  await page
    .getByRole('button', { name: /Batch initiate transfers|批量发起打款/ })
    .click();
  await expect(selectionColumn).toBeVisible();
  const unavailable = rowContaining(page, '8000000402').first();
  await expect(unavailable.locator('.vxe-cell--checkbox')).toHaveClass(
    /is--disabled/u,
  );
  await expect(unavailable).toContainText(
    /No available payment channel|无可用支付通道/,
  );
  await page.screenshot({
    path: test.info().outputPath('batch-transfer-list.png'),
    fullPage: true,
  });
  const drawer = await confirmTransferSelection(page);
  await expect(drawer.locator('.withdrawal-batch__item')).toHaveCount(1);
});

test('withdrawal transfer batch skips newly unavailable banks and initiates ready rows', async ({
  page,
}) => {
  await page.setViewportSize({ width: 1440, height: 1080 });
  await loginSuccessfully(page, 'admin', '123456');
  const initiatedIds = await openTransferBatch(page, {
    withdrawals: [
      batchTransferWithdrawal('401'),
      batchTransferWithdrawal('403'),
    ],
    unavailableIds: ['403'],
  });
  const drawer = await confirmTransferSelection(page);
  const confirm = drawer.getByRole('button', {
    name: /Confirm.*transfer|确认发起打款/,
  });
  await expect(confirm).toBeEnabled();
  await expect(confirm).toHaveText(
    /Confirm.*transfer.*\(1\)|确认发起打款（1 笔）/,
  );
  const summary = drawer.locator('.withdrawal-batch__summary');
  await expect(summary).toContainText(/2 selected|已选 2 笔/);
  await expect(summary).toContainText(/1 ready to initiate|可发起 1 笔/);
  await expect(summary).toContainText(/1 will be skipped|将跳过 1 笔/);
  for (const viewport of [
    { width: 1440, height: 1080 },
    { width: 1280, height: 720 },
  ]) {
    await page.setViewportSize(viewport);
    await expect(confirm).toBeInViewport();
    await expect(summary).toBeInViewport();
    await drawer.screenshot({
      path: test
        .info()
        .outputPath(`batch-transfer-preview-${viewport.width}.png`),
    });
  }
  await confirm.click();
  await expect.poll(() => initiatedIds).toEqual(['401']);
  await expect(
    drawer.locator('.withdrawal-batch__item').filter({ hasText: 'ID 403' }),
  ).toContainText(/Skipped|已跳过/);
  await expect(
    drawer.locator('.withdrawal-batch__item').filter({ hasText: 'ID 403' }),
  ).toContainText(
    /No available payment channel supports|当前没有支持该收款银行的可用支付通道/,
  );
  await drawer.screenshot({
    path: test.info().outputPath('batch-transfer-mixed-results.png'),
  });
});

test('withdrawal transfer batch keeps query errors separate and continues after initiation failures', async ({
  page,
}) => {
  await loginSuccessfully(page, 'admin', '123456');
  const initiatedIds = await openTransferBatch(page, {
    withdrawals: ['401', '402', '403'].map((id) => batchTransferWithdrawal(id)),
    queryFailedIds: ['402'],
    initiationFailedIds: ['401'],
  });
  const drawer = await confirmTransferSelection(page);
  await expect(
    drawer.locator('.withdrawal-batch__item').filter({ hasText: 'ID 402' }),
  ).toContainText(/Payment channels could not be loaded|支付通道加载失败/);
  const confirm = drawer.getByRole('button', {
    name: /Confirm.*transfer|确认发起打款/,
  });
  await expect(confirm).toBeEnabled();
  await expect(confirm).toHaveText(
    /Confirm.*transfer.*\(2\)|确认发起打款（2 笔）/,
  );
  await confirm.click();
  await expect.poll(() => initiatedIds).toEqual(['401', '403']);
  await expect(
    drawer.locator('.withdrawal-batch__item').filter({ hasText: 'ID 401' }),
  ).toContainText('Payment channel is unavailable.');
  await expect(
    drawer.locator('.withdrawal-batch__item').filter({ hasText: 'ID 402' }),
  ).toContainText(/Not executed|未执行/);
  await expect(
    drawer.locator('.withdrawal-batch__item').filter({ hasText: 'ID 403' }),
  ).toContainText(/Transfer initiation accepted|转账发起已受理/);
});

test('withdrawal transfer batch cannot confirm when every selected bank loses its channels', async ({
  page,
}) => {
  await loginSuccessfully(page, 'admin', '123456');
  const initiatedIds = await openTransferBatch(page, {
    withdrawals: [
      batchTransferWithdrawal('401'),
      batchTransferWithdrawal('403'),
    ],
    unavailableIds: ['401', '403'],
  });
  const drawer = await confirmTransferSelection(page);
  await expect(drawer).toContainText(
    /No withdrawals can be initiated|当前没有可发起打款的记录/,
  );
  await expect(
    drawer.getByRole('button', {
      name: /Confirm.*transfer.*\(0\)|确认发起打款（0 笔）/,
    }),
  ).toBeDisabled();
  expect(initiatedIds).toEqual([]);
});

test('failed login can be retried and the resulting session can log out', async ({
  page,
}) => {
  await page.goto('/auth/login');
  const username = page.locator('input:not([type="checkbox"])').first();
  const password = page.locator('input[type="password"]').first();
  await username.fill('admin');
  await password.fill('incorrect-password');
  await passSliderCaptcha(page);

  const failedResponse = await submitLogin(page);
  const failedBody = await readApiResponse(failedResponse);
  expect(failedBody.code).not.toBe(0);
  await expect(page).toHaveURL(/\/auth\/login/);

  await password.fill('123456');
  await passSliderCaptcha(page);
  const successResponse = await submitLogin(page);
  const successBody = await readApiResponse(successResponse);
  expect(successBody.code).toBe(0);
  await expect(page).toHaveURL(/\/dashboard/);

  await page.getByRole('banner').getByRole('button').last().click();
  await page.getByRole('menuitem', { name: /Logout|退出登录/ }).click();
  await page.getByRole('button', { name: /^(Confirm|确认)$/ }).click();
  await expect(page).toHaveURL(/\/auth\/login/);
});

test('administrator CRUD preserves unsaved edits until the operator decides', async ({
  page,
}) => {
  const usernameValue = `e2e-admin-${Date.now()}`;
  await loginSuccessfully(page, 'admin', '123456');
  await page.goto('/system/admin');
  await page
    .getByRole('button', { name: /Add administrator|新增后台管理员/ })
    .click();

  let drawer = page.getByRole('dialog').filter({
    hasText: /Add administrator|新增后台管理员/,
  });
  await drawer.getByLabel(/Username|用户名/).fill(usernameValue);
  await drawer.getByLabel(/Password|密码/).fill('Strong#123');
  await drawer.getByLabel(/Nickname|昵称/).fill('E2E Original');
  const createResponsePromise = page.waitForResponse((response) =>
    response.url().endsWith('/api/sys/admin/create'),
  );
  await drawer.getByRole('button', { name: /Confirm|确认/ }).click();
  const createResponse = await createResponsePromise;
  const createBody = await readApiResponse(createResponse);
  expect(createBody.code).toBe(0);
  await expect(drawer).toBeHidden();

  let row = rowContaining(page, usernameValue);
  await expect(row).toContainText('E2E Original');
  await row.getByRole('button', { name: /Edit|修改/ }).click();
  drawer = page.getByRole('dialog').filter({
    hasText: /Edit administrator|修改后台管理员/,
  });
  const nickname = drawer.getByLabel(/Nickname|昵称/);
  await nickname.fill('E2E Unsaved');
  await drawer.getByRole('button').first().click();
  const unsavedDialog = page.getByRole('dialog').filter({
    hasText: /Unsaved changes|未保存的修改/,
  });
  await unsavedDialog
    .getByRole('button', { name: /Keep editing|继续编辑/ })
    .click();
  await expect(nickname).toHaveValue('E2E Unsaved');

  await drawer.getByRole('button').first().click();
  await page
    .getByRole('dialog')
    .filter({ hasText: /Unsaved changes|未保存的修改/ })
    .getByRole('button', { name: /Discard changes|放弃修改/ })
    .click();
  await expect(drawer).toBeHidden();

  row = rowContaining(page, usernameValue);
  await row.getByRole('button', { name: /Edit|修改/ }).click();
  drawer = page.getByRole('dialog').filter({
    hasText: /Edit administrator|修改后台管理员/,
  });
  await drawer.getByLabel(/Nickname|昵称/).fill('E2E Saved');
  const updateResponsePromise = page.waitForResponse((response) =>
    response.url().endsWith('/api/sys/admin/update'),
  );
  await drawer.getByRole('button', { name: /Confirm|确认/ }).click();
  const updateResponse = await updateResponsePromise;
  const updateBody = await readApiResponse(updateResponse);
  expect(updateBody.code).toBe(0);
  await expect(rowContaining(page, usernameValue)).toContainText('E2E Saved');

  row = rowContaining(page, usernameValue);
  await row.getByRole('button').last().click();
  await page.getByRole('menuitem', { name: /Remove|删除/ }).click();
  const removeResponsePromise = page.waitForResponse((response) =>
    response.url().includes('/api/sys/admin/remove/'),
  );
  await page
    .getByRole('button', { name: /Confirm|确认/ })
    .last()
    .click();
  const removeResponse = await removeResponsePromise;
  const removeBody = await readApiResponse(removeResponse);
  expect(removeBody.code).toBe(0);
  await expect(rowContaining(page, usernameValue)).toHaveCount(0);
});

test('baseline administrators cannot see or call management capabilities', async ({
  page,
}) => {
  const limitedUsername = `e2e-limited-${Date.now()}`;
  const managerSession = await loginSuccessfully(page, 'admin', '123456');
  const managerHeaders = {
    Authorization: `Bearer ${managerSession.accessToken}`,
  };
  const createResponse = await page.request.post('/api/sys/admin/create', {
    data: {
      homePath: '/dashboard',
      nickname: 'E2E Limited',
      password: 'Strong#123',
      status: true,
      username: limitedUsername,
    },
    headers: managerHeaders,
  });
  const createBody = await readApiResponse(createResponse);
  expect(createBody.code).toBe(0);

  const limitedLogin = await page.request.post('/api/sys/admin/login', {
    data: { password: 'Strong#123', username: limitedUsername },
  });
  const limitedLoginBody = await readApiResponse<{
    accessToken: string;
  }>(limitedLogin);
  const limitedSession = limitedLoginBody.data;
  const forbidden = await page.request.post('/api/sys/admin/page', {
    data: { currentPage: 1, pageSize: 10 },
    headers: { Authorization: `Bearer ${limitedSession.accessToken}` },
  });
  expect(forbidden.status()).toBe(403);

  await page.evaluate(() => localStorage.clear());
  await loginSuccessfully(page, limitedUsername, 'Strong#123');
  await expect(
    page.getByText(/System Management|系统管理/, { exact: true }),
  ).toHaveCount(0);
  await page.goto('/system/admin');
  await expect(
    page.getByRole('button', { name: /Add administrator|新增后台管理员/ }),
  ).toHaveCount(0);

  const pageResponse = await page.request.post('/api/sys/admin/page', {
    data: {
      currentPage: 1,
      pageSize: 10,
      username: limitedUsername,
    },
    headers: managerHeaders,
  });
  const pageBody = await readApiResponse<{ list: Array<{ id: string }> }>(
    pageResponse,
  );
  const limitedAdmin = pageBody.data.list[0];
  if (!limitedAdmin) throw new Error('Limited administrator was not found');
  const removeResponse = await page.request.post(
    `/api/sys/admin/remove/${limitedAdmin.id}`,
    { headers: managerHeaders },
  );
  const removeBody = await readApiResponse(removeResponse);
  expect(removeBody.code).toBe(0);
});

test('Customer filters and deposit phone colors use the agreed presentation', async ({
  page,
}) => {
  test.setTimeout(90_000);
  await loginSuccessfully(page, 'admin', '123456');
  await page.goto('/customer/list');
  await expect(page.locator('.customer-list__phone').first()).toBeVisible({
    timeout: 30_000,
  });
  let source: Record<string, unknown> | undefined;
  await page.route('**/api/customer/page', async (route) => {
    const response = await route.fetch();
    const body = await readApiResponse<{
      list: Array<Record<string, unknown>>;
      totalCount: number;
    }>(response);
    source ??= body.data.list[0];
    if (!source) throw new Error('Customer fixture is missing');
    body.data.list = [
      {
        ...source,
        id: '9069001',
        phone: '9069001',
        countryAbnormal: false,
        everDeposited: true,
      },
      {
        ...source,
        id: '9069002',
        phone: '9069002',
        countryAbnormal: true,
        everDeposited: true,
      },
      {
        ...source,
        id: '9069003',
        phone: '9069003',
        countryAbnormal: false,
        everDeposited: false,
      },
    ];
    body.data.totalCount = 3;
    await route.fulfill({ response, json: body });
  });
  await page.getByRole('button', { name: /^(Search|搜索)$/ }).click();
  const yellow = page
    .locator('.customer-list__phone')
    .filter({ hasText: '9069001' });
  const red = page
    .locator('.customer-list__phone')
    .filter({ hasText: '9069002' });
  await expect(yellow).toBeVisible();
  await expect(yellow).toHaveClass(/--warning/);
  await expect(red).toHaveClass(/--danger/);
  expect(await yellow.evaluate((e) => getComputedStyle(e).color)).not.toBe(
    await red.evaluate((e) => getComputedStyle(e).color),
  );
  await expect(page.locator('input[name="nickname"]')).toHaveCount(0);
  const expand = page.getByText(/^(Expand|展开)$/);
  if (await expand.isVisible()) await expand.click();
  const activeStart = page.locator('input[name="activeRange"]');
  await expect(activeStart).toBeVisible();
  await activeStart.fill('2026-08-11 13:00:00');
  await activeStart.press('Tab');
  const registeredEnd = page.locator('input[name="registeredRange_end"]');
  await registeredEnd.fill('2026-08-10 11:00:00');
  await registeredEnd.press('Tab');
  const query = page.waitForRequest(
    (r) => r.url().endsWith('/api/customer/page') && r.method() === 'POST',
  );
  await page.getByRole('button', { name: /^(Search|搜索)$/ }).click();
  const request = await query;
  const params = request.postDataJSON();
  expect(params.activeTimeFrom).toBeTruthy();
  expect(params.createTimeTo).toBeTruthy();
  expect(params).not.toHaveProperty('nickname');
  expect(params).not.toHaveProperty('activeRange');
  await page.screenshot({
    path: test.info().outputPath('customer-filters.png'),
    fullPage: true,
  });
});

test('Customer administration stays read-only and handles credential and detail workflows', async ({
  page,
}) => {
  await loginSuccessfully(page, 'admin', '123456');
  await page.goto('/customer/list');

  const customerRow = rowContaining(page, '80666888');
  const detailButton = page.getByRole('button', {
    name: /Details|详情/,
  });
  const customerActionRow = page.getByRole('row').filter({
    has: detailButton,
  });
  const customerActions = customerActionRow.getByRole('button').last();
  await expect(customerRow).toContainText('+234 80666888');
  await expect(customerRow).toContainText('0.00');
  await expect(customerRow).not.toContainText('NGN');
  await expect(detailButton).toBeVisible();
  await expect(customerActions).toBeVisible();
  await expect(
    page.getByRole('columnheader', { name: /^(Agent|代理)$/u }),
  ).toHaveCount(0);
  await expect(
    page.getByRole('columnheader', { name: /^(Referrer|邀请人)$/u }),
  ).toBeVisible();
  await expect(
    page.getByRole('button', { name: /Add Customer|新增客户/ }),
  ).toHaveCount(0);

  await detailButton.click();
  const detailDrawer = page.getByRole('dialog').filter({
    hasText: /Customer detail|客户详情/,
  });
  await expect(detailDrawer).toContainText(/Registration network|注册网络/);
  await expect(detailDrawer).toContainText('127.0.0.1');
  await expect(detailDrawer).not.toContainText(/\$2[aby]\$|Strong#123/u);
  await expect(detailDrawer.locator('input[type="password"]')).toHaveCount(0);
  await detailDrawer.getByRole('button').first().click();
  await expect(detailDrawer).toBeHidden();

  await customerActions.click();
  await expect(
    page.getByRole('menuitem', { name: /Set as agent|设为代理/u }),
  ).toBeVisible();
  await page
    .getByRole('menuitem', { name: /Replace password|重置密码/ })
    .click();
  const passwordDrawer = page.getByRole('dialog').filter({
    hasText: /Replace Customer password|重置客户密码/,
  });
  await passwordDrawer.getByLabel(/New password|新密码/).fill('Ää12345#');
  await passwordDrawer.getByLabel(/Confirm password|确认密码/).fill('Ää12345#');
  const replaceResponsePromise = page.waitForResponse((response) =>
    response.url().endsWith('/api/customer/password/replace'),
  );
  await passwordDrawer.getByRole('button', { name: /Confirm|确认/ }).click();
  const replaceBody = await readApiResponse(await replaceResponsePromise);
  expect(replaceBody.code).toBe(0);
  await expect(passwordDrawer).toBeHidden();

  await customerActions.click();
  await page
    .getByRole('menuitem', {
      name: /Reset payment password|重置支付密码/,
    })
    .click();
  const resetDialog = page.getByRole('dialog').filter({
    hasText: /Reset payment password|重置支付密码/,
  });
  await expect(resetDialog).not.toContainText(
    /No replacement password will be generated|系统不会生成替代密码/,
  );
  const resetResponsePromise = page.waitForResponse((response) =>
    response.url().endsWith('/api/customer/payment-password/reset'),
  );
  await resetDialog
    .getByRole('button', { name: /^(OK|Confirm|确定|确认)$/ })
    .click();
  const resetBody = await readApiResponse(await resetResponsePromise);
  expect(resetBody.code).toBe(0);

  const statusSwitch = customerRow.getByRole('switch', {
    name: /Status|状态/,
  });
  const statusDialogs = page.getByRole('dialog').filter({
    hasText: /Change Customer status|修改客户状态/,
  });
  await expect(statusSwitch).toBeChecked();
  await customerRow.getByText(/^(Enabled|已启用)$/).click();
  const disableResponsePromise = page.waitForResponse((response) =>
    response.url().endsWith('/api/customer/status/update'),
  );
  await expect(statusDialogs).toHaveCount(1);
  await statusDialogs
    .getByRole('button', { name: /^(OK|Confirm|确定|确认)$/ })
    .click();
  const disableBody = await readApiResponse(await disableResponsePromise);
  expect(disableBody.code).toBe(0);
  await expect(statusSwitch).not.toBeChecked();
  await expect(statusDialogs).toHaveCount(0);

  await customerRow.getByText(/^(Disabled|已禁用)$/).click();
  const enableResponsePromise = page.waitForResponse((response) =>
    response.url().endsWith('/api/customer/status/update'),
  );
  await expect(statusDialogs).toHaveCount(1);
  await statusDialogs
    .getByRole('button', { name: /^(OK|Confirm|确定|确认)$/ })
    .click();
  const enableBody = await readApiResponse(await enableResponsePromise);
  expect(enableBody.code).toBe(0);
  await expect(statusSwitch).toBeChecked();
  await expect(statusDialogs).toHaveCount(0);

  await page.route(/\/api\/customer\/info\/\d+$/, async (route) => {
    await route.fulfill({
      body: JSON.stringify({ code: 50_000, error: 'test failure' }),
      contentType: 'application/json',
      status: 500,
    });
  });
  await detailButton.click();
  const failedDetailDrawer = page.getByRole('dialog').filter({
    hasText: /Customer detail|客户详情/,
  });
  await expect(failedDetailDrawer).toContainText(
    /Customer detail could not be loaded|客户详情加载失败/,
  );
  await expect(
    failedDetailDrawer.getByRole('button', { name: /Retry|重试/ }),
  ).toBeVisible();
});

test('a dynamic Message Key is created without overwriting an existing resource', async ({
  page,
}) => {
  const messageKey = `e2e.message.key${Date.now()}`;
  const retryKey = `e2e.message.retry${Date.now()}`;
  const managerSession = await loginSuccessfully(page, 'admin', '123456');
  const headers = { Authorization: `Bearer ${managerSession.accessToken}` };

  await page.goto('/system/i18n-message');
  await page.getByRole('button', { name: /Create|新增/ }).click();
  const drawer = page.getByRole('dialog').filter({
    hasText: /Create internationalization message|新增国际化消息/,
  });
  await drawer.getByLabel(/Message Key/).fill(messageKey);
  await drawer.getByLabel('en-US').fill('E2E original message');
  await drawer.getByLabel('zh-CN').fill('E2E 原始消息');
  const createResponsePromise = page.waitForResponse((response) =>
    response.url().endsWith('/api/sys/i18n-message/create'),
  );
  await drawer.getByRole('button', { name: /Confirm|确认/ }).click();
  const createResponse = await createResponsePromise;
  const createBody = await readApiResponse<{
    category: string;
    messageKey: string;
  }>(createResponse);
  expect(createBody.code).toBe(0);
  expect(createBody.data.messageKey).toBe(messageKey);
  await expect(drawer).toBeHidden();

  const pageResponsePromise = page.waitForResponse((response) =>
    response.url().endsWith('/api/sys/i18n-message/page'),
  );
  await page
    .getByRole('textbox', { name: 'Message Key', exact: true })
    .fill(messageKey);
  await page.getByRole('button', { name: /^(Search|搜索)$/ }).click();
  await pageResponsePromise;
  await expect(rowContaining(page, messageKey)).toContainText(
    'E2E original message',
  );

  await page.getByRole('button', { name: /Create|新增/ }).click();
  await drawer.getByLabel(/Message Key/).fill(messageKey);
  await drawer.getByLabel('en-US').fill('E2E replacement message');
  await drawer.getByLabel('zh-CN').fill('E2E 替换消息');
  const duplicateResponsePromise = page.waitForResponse((response) =>
    response.url().endsWith('/api/sys/i18n-message/create'),
  );
  await drawer.getByRole('button', { name: /Confirm|确认/ }).click();
  const duplicateResponse = await duplicateResponsePromise;
  const duplicateBody = await readApiResponse(duplicateResponse);
  expect(duplicateBody.code).toBe(10_001);
  await expect(
    page.getByText(/Message Key (?:already exists|已存在)/),
  ).toBeVisible();
  await expect(drawer).toBeVisible();
  await expect(drawer.getByLabel(/Message Key/)).toHaveValue(messageKey);
  await expect(drawer.getByLabel('en-US')).toHaveValue(
    'E2E replacement message',
  );

  await drawer.getByLabel(/Message Key/).fill(retryKey);
  const retryResponsePromise = page.waitForResponse((response) =>
    response.url().endsWith('/api/sys/i18n-message/create'),
  );
  await drawer.getByRole('button', { name: /Confirm|确认/ }).click();
  const retryResponse = await retryResponsePromise;
  const retryBody = await readApiResponse(retryResponse);
  expect(retryBody.code).toBe(0);
  await expect(drawer).toBeHidden();

  const valuesResponse = await page.request.post(
    `/api/sys/i18n-message/values/${encodeURIComponent(messageKey)}`,
    { headers },
  );
  const valuesBody = await readApiResponse(valuesResponse);
  expect(valuesBody.data).toMatchObject({
    category: createBody.data.category,
    messageKey,
    values: expect.arrayContaining([
      { locale: 'en-US', value: 'E2E original message' },
      { locale: 'zh-CN', value: 'E2E 原始消息' },
    ]),
  });

  const removeResponse = await page.request.post(
    `/api/sys/i18n-message/remove/${encodeURIComponent(messageKey)}`,
    { headers },
  );
  const removeBody = await readApiResponse(removeResponse);
  expect(removeBody.code).toBe(0);

  const removeRetryResponse = await page.request.post(
    `/api/sys/i18n-message/remove/${encodeURIComponent(retryKey)}`,
    { headers },
  );
  const removeRetryBody = await readApiResponse(removeRetryResponse);
  expect(removeRetryBody.code).toBe(0);
});

test('Customer descendants use the hidden route, paginate and export all members', async ({
  page,
}, testInfo) => {
  test.setTimeout(120_000);
  const session = await loginSuccessfully(page, 'admin', '123456');
  const headers = { Authorization: `Bearer ${session.accessToken}` };
  const suffix = String(Date.now()).slice(-6);
  async function register(index: number, invitationCode: string) {
    const phone = `87${suffix}${String(index).padStart(2, '0')}`;
    const registration = await page.request.post('/api/customer/register', {
      data: { dialCode: '234', phone, password: 'Strong#456', invitationCode },
    });
    const registered = await readApiResponse(registration);
    expect(registered.code).toBe(0);
    const response = await page.request.post('/api/customer/page', {
      headers,
      data: { phone, currentPage: 1, pageSize: 20 },
    });
    const body = await readApiResponse<{
      list: Array<{ id: string; phone: string }>;
    }>(response);
    const customer = body.data.list.find((row) => row.phone === phone);
    if (!customer) throw new Error('Registered customer is missing');
    const detail = await page.request.get(`/api/customer/info/${customer.id}`, {
      headers,
    });
    const info = await readApiResponse<{ invitationCode: string }>(detail);
    return { ...customer, invitationCode: info.data.invitationCode };
  }
  const root = await register(0, '666888');
  const first = await register(1, root.invitationCode);
  for (let index = 2; index <= 22; index++)
    await register(index, root.invitationCode);
  let parent = first;
  for (let index = 23; index <= 26; index++)
    parent = await register(index, parent.invitationCode);
  const deepest = parent;
  await page.goto('/customer/list');
  await page.getByLabel(/Phone|手机号/u).fill(root.phone);
  await page.getByRole('button', { name: /^(Search|搜索)$/u }).click();
  const row = rowContaining(page, root.phone);
  await expect(row).toBeVisible();
  await page.screenshot({
    path: testInfo.outputPath('customer-actions.png'),
    fullPage: true,
  });
  await expect(
    page.getByRole('button', { name: /^(Team info|团队信息)$/u }),
  ).toHaveCount(0);
  const listResponse = page.waitForResponse((response) =>
    response.url().endsWith('/api/customer/team/page'),
  );
  await page.getByRole('button', { name: /^(Team members|团队)$/u }).click();
  const firstPage = await readApiResponse<{
    list: Array<{ depth: number }>;
    totalCount: number;
  }>(await listResponse);
  expect(firstPage.data.totalCount).toBe(26);
  expect(firstPage.data.list.every((member) => member.depth === 1)).toBe(true);
  await expect(page).toHaveURL(new RegExp(`/customer/${root.id}/team$`, 'u'));
  await expect(
    page.getByRole('heading', { name: /^(Team members|团队成员)$/u }),
  ).toHaveCount(0);
  const header = page.locator('.customer-descendants__header');
  const backButton = header.getByRole('button', {
    name: /Back to customer list|返回客户列表/u,
  });
  await expect(header.getByText(/Customer ID:|客户 ID：/u)).toHaveCount(0);
  await expect(backButton).toBeVisible();
  await header.screenshot({
    path: testInfo.outputPath('customer-descendants-header-desktop.png'),
  });
  const desktopViewport = page.viewportSize();
  if (!desktopViewport) throw new Error('Desktop viewport is missing');
  await page.setViewportSize({ width: 375, height: 812 });
  await expect(backButton).toBeVisible();
  await expect(
    page.getByRole('heading', { name: /^(Team members|团队成员)$/u }),
  ).toHaveCount(0);
  await header.screenshot({
    path: testInfo.outputPath('customer-descendants-header-narrow.png'),
  });
  await page.setViewportSize(desktopViewport);
  await expect(page.getByRole('columnheader')).toHaveText([
    /^(Level|层级)$/u,
    /^(Phone number|手机号)$/u,
    /^(Referrer phone|邀请人手机号)$/u,
    /^(VIP level|VIP 等级)$/u,
    /^(Cumulative experience|累计经验)$/u,
    /^(Balance|余额)$/u,
    /^(Compute Wallet balance|算力钱包余额)$/u,
    /^(Compute earnings|算力收益金额)$/u,
    /^(Total deposit amount|累计充值金额)$/u,
    /^(Total withdrawal amount|累计提现金额)$/u,
    /^(Active time|活跃时间)$/u,
    /^(Real customer|真实客户)$/u,
    /^(Registered|注册时间)$/u,
  ]);
  await expect(
    page.getByRole('columnheader', {
      name: /^(Nickname|昵称|Account status|账户状态)$/u,
    }),
  ).toHaveCount(0);
  await expect(rowContaining(page, first.phone)).toContainText('0.00');
  await expect(rowContaining(page, first.phone)).not.toContainText('NGN');
  await page.screenshot({
    path: testInfo.outputPath('customer-descendants-columns-left.png'),
    fullPage: true,
  });
  const memberScrollbar = page.locator('.vxe-table--scroll-x-handle').first();
  await memberScrollbar.evaluate((element) => {
    element.scrollLeft = element.scrollWidth;
  });
  await expect(
    page.getByRole('columnheader', { name: /^(Registered|注册时间)$/u }),
  ).toBeInViewport();
  await page.screenshot({
    path: testInfo.outputPath('customer-descendants-columns-right.png'),
    fullPage: true,
  });
  await memberScrollbar.evaluate((element) => {
    element.scrollLeft = 0;
  });
  await expect(
    page.getByRole('columnheader', { name: /^(Level|层级)$/u }),
  ).toBeInViewport();
  await expect(
    page.locator('aside').getByText(/^(Team members|团队成员)$/u),
  ).toHaveCount(0);
  const nextResponse = page.waitForResponse((response) =>
    response.url().endsWith('/api/customer/team/page'),
  );
  await page.locator('.vxe-pager--next-btn').click();
  const next = await readApiResponse<{
    list: Array<{ depth: number; id: string }>;
  }>(await nextResponse);
  expect(next.data.list).toContainEqual(
    expect.objectContaining({ id: deepest.id, depth: 5 }),
  );
  await expect(rowContaining(page, deepest.phone)).toBeVisible();
  const downloadPromise = page.waitForEvent('download');
  await page.getByRole('button', { name: /^(Export|导出)$/u }).click();
  const download = await downloadPromise;
  expect(download.suggestedFilename()).toMatch(
    new RegExp(
      `^(Team members|团队成员)_${root.id}_\\d{4}-\\d{2}-\\d{2}_\\d{6}\\.xlsx$`,
      'u',
    ),
  );
  await download.saveAs(testInfo.outputPath('customer-team-members.xlsx'));
  expect(await download.failure()).toBeNull();
  await expect(page.locator('.vxe-pager--num-btn.is--active')).toHaveText('2');
  await expect(rowContaining(page, deepest.phone)).toBeVisible();
  await page.screenshot({
    path: testInfo.outputPath('customer-descendants.png'),
    fullPage: true,
  });
  const subtreeResponse = page.waitForResponse((response) =>
    response.url().endsWith('/api/customer/team/page'),
  );
  await page.goto(`/customer/${first.id}/team`);
  const subtree = await readApiResponse<{
    list: Array<{ depth: number; id: string }>;
    totalCount: number;
  }>(await subtreeResponse);
  expect(subtree.data.totalCount).toBe(4);
  expect(subtree.data.list).toContainEqual(
    expect.objectContaining({ id: deepest.id, depth: 4 }),
  );
  await expect(header.getByText(/Customer ID:|客户 ID：/u)).toHaveCount(0);
  await page.reload();
  await expect(rowContaining(page, deepest.phone)).toBeVisible();
  await page
    .getByRole('button', { name: /Back to customer list|返回客户列表/u })
    .click();
  await expect(page).toHaveURL(/\/customer\/list$/u);
});

test('Cash Bonus settings preview a draft without publishing it', async ({
  page,
}, testInfo) => {
  test.setTimeout(90_000);
  await loginSuccessfully(page, 'admin', '123456');
  await page.goto('/cash-bonus/settings');
  const amount = page.getByRole('textbox', {
    name: /Bonus amount per person|每人可领取金额/u,
  });
  await expect(amount).toBeVisible({ timeout: 30_000 });
  const original = await amount.inputValue();
  await amount.fill('720015.25');
  const calculated = page.waitForResponse((response) =>
    response.url().endsWith('/api/cash-bonus-admin/estimate'),
  );
  await page
    .getByRole('button', { name: /Estimate payout|估算发放金额/u })
    .click();
  const estimate = await readApiResponse(await calculated);
  expect(estimate.code).toBe(0);
  await page.getByRole('button', { name: /Save settings|保存设置/u }).click();
  const review = page.getByRole('dialog');
  await expect(review).toContainText('720,015.25');
  await page.screenshot({
    animations: 'disabled',
    path: testInfo.outputPath('cash-bonus-review.png'),
    fullPage: true,
  });
  await review.getByRole('button', { name: /Cancel|取消/u }).click();
  await page.reload();
  await expect(amount).toHaveValue(original);
});
