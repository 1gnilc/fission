import type { Page } from 'playwright/test';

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

test('Lottery administration edits round configuration and saves virtual winners', async ({
  page,
}, testInfo) => {
  test.setTimeout(120_000);
  const session = await loginSuccessfully(page, 'admin', '123456');
  const headers = { Authorization: `Bearer ${session.accessToken}` };
  const name = `Lottery admin ${Date.now()}`;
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
  const created = await page.request.post('/api/lottery-admin/create', {
    headers,
    data: {
      name,
      startTime: new Date(starts).toISOString(),
      drawTime: new Date(starts + 3_600_000).toISOString(),
      virtualEntryCount: '25',
      prizes: Array.from({ length: 10 }, (_, index) => ({
        tier: index + 1,
        slotCount: 1,
        amount: '100.00',
      })),
    },
  });
  const round = await readApiResponse<string>(created);
  expect(round.code).toBe(0);
  await page.goto('/lottery/round');
  await page.getByLabel(/Round name|期次名称/).fill(name);
  const row = rowContaining(page, name);
  await expect(row).toBeVisible();
  await expect(
    page.getByRole('button', { name: /Edit round|编辑期次/ }),
  ).toHaveCount(1);
  await page.getByRole('button', { name: /Edit round|编辑期次/ }).click();
  let drawer = page
    .getByRole('dialog')
    .filter({ hasText: /Edit round|编辑期次/ });
  await drawer.getByLabel(/Virtual entry count|虚拟参与次数/).fill('75');
  const updateResponse = page.waitForResponse((response) =>
    response.url().endsWith(`/api/lottery-admin/update/${round.data}`),
  );
  await drawer.getByRole('button', { name: /Confirm|确认/ }).click();
  const updated = await readApiResponse(await updateResponse);
  expect(updated.code).toBe(0);
  await expect(drawer).toBeHidden();
  await expect(row).toContainText('75');
  await page.getByRole('button', { name: /Winners|中奖名单/ }).click();
  drawer = page.getByRole('dialog').filter({ hasText: /Winners|中奖名单/ });
  await drawer.getByLabel(/Winners|中奖名单/).press('ArrowDown');
  await page.getByRole('option', { name: /Virtual winner|虚拟中奖人/ }).click();
  await drawer.getByRole('button', { name: /Add winner|添加中奖人/ }).click();
  await expect(drawer.getByRole('listitem')).toHaveCount(0);
  await drawer.getByLabel(/Phone number|手机号/).fill('8001234567');
  await drawer.getByRole('button', { name: /Add winner|添加中奖人/ }).click();
  await expect(
    drawer.getByText('+234 8001234567', { exact: true }),
  ).toBeVisible();
  await expect(drawer.getByLabel(/Phone number|手机号/)).toHaveValue('');
  await expect(
    drawer.getByText(
      /Enter a supported country code and 1–15 phone digits|请输入支持的国家码和1至15位手机号/,
    ),
  ).toBeHidden();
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
    winners: { number: string; phone: string }[];
  }>(info);
  expect(detail.data.actualEntryCount).toBe('0');
  expect(detail.data.winners).toHaveLength(1);
  expect(detail.data.winners[0]?.phone).toBe('8001234567');
  expect(detail.data.winners[0]?.number).toMatch(/^\d+$/u);
  await page.screenshot({
    path: testInfo.outputPath('lottery-admin.png'),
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
  await expect(customerRow).toContainText('NGN 0.00');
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
