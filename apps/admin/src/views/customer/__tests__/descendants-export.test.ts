import type { CustomerApi } from '#/api';

import { getCurrentTimezone, setCurrentTimezone } from '@vben/utils';

import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { read, utils } from 'xlsx';

import { useColumns } from '../team-members/data';
import { createCustomerDescendantsSpreadsheet } from '../team-members/export';

const runtime = vi.hoisted(() => ({
  getCustomerDescendantPage: vi.fn(),
  locale: 'translated',
}));

vi.mock('#/api', () => ({
  getCustomerDescendantPage: runtime.getCustomerDescendantPage,
}));
vi.mock('#/locales', () => ({
  $t: (key: string, values?: { level: number }) =>
    values
      ? `${runtime.locale}:${key}:${values.level}`
      : `${runtime.locale}:${key}`,
}));

function descendant(index: number): CustomerApi.Descendant {
  return {
    ...(index === 0 ? { activeTime: '2026-10-18T09:10:11Z' } : {}),
    balance: '11223344556677889.112233',
    computeEarningTotal: '33445566778899001.334455',
    computeWalletBalance: '22334455667788990.223344',
    depth: index + 1,
    depositTotal: '12345678901234567.123456',
    dialCode: '234',
    id: String(index),
    phone: `001${String(index).padStart(8, '0')}`,
    realCustomer: index % 2 === 0,
    referrerDialCode: '1',
    referrerPhone: '0012345678',
    registrationTime: '2026-10-18T10:20:30Z',
    vipExperience: '123456789012345678901.10',
    vipLevel: index % 11,
    withdrawTotal: '98765432109876543.654321',
  };
}

async function readSpreadsheet(blob: Blob) {
  const workbook = read(await blob.arrayBuffer(), {
    cellStyles: true,
    type: 'array',
  });
  const worksheet = workbook.Sheets['Team members'];
  if (!worksheet) throw new Error('Team members worksheet is missing');
  const values: Array<Array<number | string>> = utils.sheet_to_json(worksheet, {
    header: 1,
  });
  return { values, worksheet };
}

describe('customer descendant spreadsheet', () => {
  let previousTimezone: string;

  beforeEach(() => {
    vi.clearAllMocks();
    runtime.locale = 'translated';
    previousTimezone = getCurrentTimezone();
    setCurrentTimezone('Africa/Lagos');
  });

  afterEach(() => setCurrentTimezone(previousTimezone));

  it('exports all pages in order with exact text, captured labels and display timezone', async () => {
    const members = Array.from({ length: 205 }, (_, index) =>
      descendant(index),
    );
    runtime.getCustomerDescendantPage
      .mockResolvedValueOnce({ list: members.slice(0, 200), totalPage: 2 })
      .mockResolvedValueOnce({ list: members.slice(200), totalPage: 99 });
    const columns = useColumns();
    const exporting = createCustomerDescendantsSpreadsheet('root-7', {
      columns,
      sheetName: 'Team members',
    });
    runtime.locale = 'changed';
    setCurrentTimezone('Asia/Tokyo');
    const blob = await exporting;
    expect(blob.type).toBe(
      'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    );
    const { values, worksheet } = await readSpreadsheet(blob);
    expect(runtime.getCustomerDescendantPage.mock.calls).toEqual([
      [{ customerId: 'root-7', currentPage: 1, pageSize: 200 }],
      [{ customerId: 'root-7', currentPage: 2, pageSize: 200 }],
    ]);
    expect(values).toHaveLength(206);
    expect(values[0]).toEqual([
      'translated:page.customer.team.depth',
      'translated:page.customer.team.phone',
      'translated:page.customer.team.referrerPhone',
      'translated:page.vip.level',
      'translated:page.vip.experience',
      'translated:page.customer.table.balance',
      'translated:page.computeWallet.balance',
      'translated:page.computeWallet.earningTotal',
      'translated:page.customer.team.depositTotal',
      'translated:page.customer.team.withdrawTotal',
      'translated:page.customer.table.activeTime',
      'translated:page.customer.team.realCustomer',
      'translated:page.customer.team.registrationTime',
    ]);
    expect(values.slice(1).map((row) => row[0])).toEqual(
      members.map((member) => member.depth),
    );
    expect(values[1]).toEqual([
      1,
      '+234 00100000000',
      '+1 0012345678',
      'translated:page.vip.standardMember',
      '123,456,789,012,345,678,901.1',
      '11223344556677889.112233',
      '22334455667788990.223344',
      '33445566778899001.334455',
      '12345678901234567.123456',
      '98765432109876543.654321',
      '2026-10-18 10:10:11',
      'translated:page.customer.realCustomer.true',
      '2026-10-18 11:20:30',
    ]);
    expect(values[2]?.[3]).toBe('translated:page.vip.levelName:1');
    expect(values[2]?.slice(10, 12)).toEqual([
      '',
      'translated:page.customer.realCustomer.false',
    ]);
    expect(values.at(-1)?.slice(0, 3)).toEqual([
      205,
      '+234 00100000204',
      '+1 0012345678',
    ]);
    expect(worksheet.A2).toMatchObject({ t: 'n', v: 1 });
    for (const column of [
      'B',
      'C',
      'D',
      'E',
      'F',
      'G',
      'H',
      'I',
      'J',
      'K',
      'L',
      'M',
    ]) {
      expect(worksheet[`${column}2`]).toMatchObject({ t: 's' });
      expect(worksheet[`${column}2`]).not.toHaveProperty('f');
    }
    expect(worksheet['!cols']).toHaveLength(13);
    expect(worksheet['!cols']?.every(({ wch }) => wch && wch >= 12)).toBe(true);
  });

  it('keeps the column headers when no descendants exist', async () => {
    runtime.getCustomerDescendantPage.mockResolvedValue({
      list: [],
      totalPage: 0,
    });
    const columns = useColumns();
    const blob = await createCustomerDescendantsSpreadsheet('root-7', {
      columns,
      sheetName: 'Team members',
    });
    const { values } = await readSpreadsheet(blob);
    expect(values).toEqual([columns.map(({ title }) => title)]);
    expect(runtime.getCustomerDescendantPage).toHaveBeenCalledTimes(1);
  });

  it('rejects a failed later page without producing a partial spreadsheet', async () => {
    const failure = new Error('Page two failed');
    runtime.getCustomerDescendantPage
      .mockResolvedValueOnce({ list: [descendant(0)], totalPage: 2 })
      .mockRejectedValueOnce(failure);
    await expect(
      createCustomerDescendantsSpreadsheet('root-7', {
        columns: useColumns(),
        sheetName: 'Team members',
      }),
    ).rejects.toBe(failure);
    expect(runtime.getCustomerDescendantPage).toHaveBeenCalledTimes(2);
  });
});
