import { describe, expect, it } from 'vitest';

import homeViewSource from '#/views/home/index.vue?raw';

describe('home view styles', () => {
  it('fills both Home news title lines without preserving whole words', () => {
    const articleTitleStyles = homeViewSource.match(
      /&__article-title\s*\{(?<styles>[^}]*)\}/u,
    )?.groups?.styles;

    expect(articleTitleStyles).toMatch(/-webkit-line-clamp:\s*2;/u);
    expect(articleTitleStyles).toMatch(/word-break:\s*break-all;/u);
    expect(articleTitleStyles).not.toMatch(/white-space:\s*nowrap;/u);
  });
});
