import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { describe, expect, it } from 'vitest';

const FINANCE_DRAWER_PATHS = [
  '../deposit/index.vue',
  '../deposit/modules/completion.vue',
  '../deposit/modules/detail.vue',
  '../payment-bank/modules/import.vue',
  '../withdrawal/index.vue',
  '../withdrawal/modules/detail.vue',
  '../withdrawal/modules/operation.vue',
  '../withdrawal/modules/recipient.vue',
  '../withdrawal/modules/transfer-initiation.vue',
];

function source(relativePath: string) {
  return readFileSync(
    resolve(
      process.cwd(),
      'apps/admin/src/views/finance/__tests__',
      relativePath,
    ),
    'utf8',
  );
}

describe('finance Drawer contracts', () => {
  it.each(FINANCE_DRAWER_PATHS)(
    'uses Vben Drawer instead of Element Plus Dialog in %s',
    (relativePath) => {
      expect(source(relativePath)).not.toContain('ElDialog');
    },
  );

  it('keeps callback logs and payload in the Deposit detail Drawer', () => {
    const detailSource = source('../deposit/modules/detail.vue');

    expect(detailSource).toContain('getProviderCallbackLogPage');
    expect(detailSource).toContain('getProviderCallbackPayload');
    expect(detailSource).toContain('getPaymentTransactionData');
  });

  it('keeps long payment data inside a stable detail value column', () => {
    const depositDetailSource = source('../deposit/modules/detail.vue');
    const withdrawalDetailSource = source('../withdrawal/modules/detail.vue');

    expect(depositDetailSource).toContain('label-width="10rem"');
    expect(depositDetailSource).toMatch(
      /\.deposit-detail__descriptions :deep\(\.el-descriptions__table\)\s*\{[^}]*table-layout: fixed;/su,
    );
    expect(depositDetailSource).toMatch(
      /\.deposit-detail__data\s*\{[^}]*min-width: 0;/su,
    );
    expect(depositDetailSource).toMatch(
      /\.deposit-detail__data\s*\{[^}]*max-width: 100%;/su,
    );
    expect(withdrawalDetailSource).toMatch(
      /\.withdrawal-detail__data\s*\{[^}]*min-width: 0;/su,
    );
    expect(withdrawalDetailSource).toMatch(
      /\.withdrawal-detail__data\s*\{[^}]*max-width: 100%;/su,
    );
  });
});
