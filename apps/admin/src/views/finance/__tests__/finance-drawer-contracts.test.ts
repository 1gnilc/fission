import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { describe, expect, it } from 'vitest';

const FINANCE_DRAWER_PATHS = [
  '../deposit/index.vue',
  '../deposit/modules/completion.vue',
  '../deposit/modules/detail.vue',
  '../payment-bank/modules/import.vue',
  '../payment-transaction/modules/detail.vue',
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

  it('reuses one lazy payment evidence component in every diagnostic Drawer', () => {
    const evidenceSource = source('../components/payment-evidence.vue');
    const detailSources = [
      source('../deposit/modules/detail.vue'),
      source('../payment-transaction/modules/detail.vue'),
      source('../withdrawal/modules/detail.vue'),
    ];

    expect(evidenceSource).toContain('getProviderCallbackLogPage');
    expect(evidenceSource).toContain('getProviderCallbackPayload');
    expect(evidenceSource).toContain('getPaymentTransactionData');
    expect(evidenceSource).toContain('height: 360');
    for (const detailSource of detailSources) {
      expect(detailSource).toContain('PaymentEvidence');
    }
  });

  it('keeps long payment data inside a stable detail value column', () => {
    const depositDetailSource = source('../deposit/modules/detail.vue');
    const withdrawalDetailSource = source('../withdrawal/modules/detail.vue');
    const evidenceSource = source('../components/payment-evidence.vue');

    expect(depositDetailSource).toContain('sm:max-w-7xl');
    expect(withdrawalDetailSource).toContain('sm:max-w-7xl');
    expect(depositDetailSource).toContain('label-width="10rem"');
    expect(depositDetailSource).toMatch(
      /\.deposit-detail__descriptions :deep\(\.el-descriptions__table\)\s*\{[^}]*table-layout: fixed;/su,
    );
    expect(evidenceSource).toMatch(
      /\.payment-evidence__data\s*\{[^}]*min-width: 0;/su,
    );
    expect(evidenceSource).toMatch(
      /\.payment-evidence__data\s*\{[^}]*max-width: 100%;/su,
    );
    expect(evidenceSource).toMatch(
      /\.payment-evidence__callback-grid[^}]*:deep\(\.vxe-cell\)[^{]*\{[^}]*white-space: normal;/su,
    );
    expect(withdrawalDetailSource).toMatch(
      /\.withdrawal-detail__attempt\s*\{[^}]*overflow-wrap: anywhere;/su,
    );
  });
});
