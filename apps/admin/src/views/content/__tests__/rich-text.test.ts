import { describe, expect, it } from 'vitest';

import { hasRichTextContent } from '../rich-text';

describe('rich text content detection', () => {
  it('rejects empty markup and non-breaking whitespace', () => {
    expect(hasRichTextContent('')).toBe(false);
    expect(hasRichTextContent('<p><br></p>')).toBe(false);
    expect(hasRichTextContent('<p>&nbsp;</p>')).toBe(false);
  });

  it('accepts visible Unicode text and image-only content', () => {
    expect(hasRichTextContent('<p>Ẹ káàbọ̀</p>')).toBe(true);
    expect(
      hasRichTextContent('<img data-object-key="images/about-us.png">'),
    ).toBe(true);
  });
});
