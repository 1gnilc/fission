import { describe, expect, it } from 'vitest';

import marketViewSource from '#/views/market/index.vue?raw';

describe('market view styles', () => {
  it('pairs the order option field background with its contrasting text color', () => {
    const orderOptionStyles = marketViewSource.match(
      /&__order-option\s*\{(?<styles>.*?)\n\s+input\s*\{/su,
    )?.groups?.styles;

    expect(orderOptionStyles).toMatch(/background:\s*var\(--color-field\);/u);
    expect(orderOptionStyles).toMatch(/color:\s*var\(--color-field-text\);/u);
  });
});
