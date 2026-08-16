import { readFileSync } from 'node:fs';

import { describe, expect, it } from 'vitest';

const pageStyles = readFileSync('src/styles/page.css', 'utf8');

describe('mobile page styles', () => {
  it('keeps the document as the vertical scroll container', () => {
    expect(pageStyles).toMatch(/\.mobile-page\s*\{[^}]*overflow-x:\s*clip;/su);
  });
});
