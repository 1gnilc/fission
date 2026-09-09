import { Editor } from '@tiptap/core';
import { describe, expect, it, vi } from 'vitest';

import { createDefaultTiptapExtensions } from './extensions';
import { createToolbarGroups, getTextStyleSelection } from './toolbar';

describe('tiptap toolbar image contract', () => {
  it('offers both external URL and Managed Image upload when configured', () => {
    const imageAction = createToolbarGroups({
      upload: vi.fn(async () => ({ objectKey: 'content/image.png', url: '' })),
    })
      .flat()
      .find((action) =>
        action.menu?.items.some((item) => item.shortLabel === 'UPL'),
      );

    expect(imageAction?.menu?.items.map((item) => item.shortLabel)).toEqual([
      'URL',
      'UPL',
    ]);
  });

  it('detects mixed text styles across the complete selection', () => {
    const editor = new Editor({
      content:
        '<p><span style="color: #ff0000; font-size: 14px">Red</span><span style="color: #0000ff; font-size: 24px">Blue</span></p>',
      extensions: createDefaultTiptapExtensions(),
    });
    editor.commands.setTextSelection({ from: 1, to: 8 });

    expect(getTextStyleSelection(editor, 'color')).toEqual({
      mixed: true,
      value: undefined,
    });
    expect(getTextStyleSelection(editor, 'fontSize')).toEqual({
      mixed: true,
      value: undefined,
    });
    editor.destroy();
  });

  it('applies a custom pixel size without clearing the selected color', () => {
    const editor = new Editor({
      content: '<p><span style="color: #123abc">Body</span></p>',
      extensions: createDefaultTiptapExtensions(),
    });
    editor.commands.setTextSelection({ from: 1, to: 5 });
    const fontSize = createToolbarGroups()
      .flat()
      .find((action) => action.customInput?.suffix === 'px');

    fontSize?.customInput?.apply(editor, '22');

    expect(editor.getAttributes('textStyle')).toMatchObject({
      color: '#123abc',
      fontSize: '22px',
    });
    fontSize?.customInput?.clear(editor);
    expect(editor.getAttributes('textStyle')).toMatchObject({
      color: '#123abc',
      fontSize: null,
    });
    editor.destroy();
  });

  it('offers unique text color presets', () => {
    const textColor = createToolbarGroups()
      .flat()
      .find((action) => action.customInput?.inputType === 'color');
    const colors = textColor?.palette?.colors ?? [];

    expect(new Set(colors).size).toBe(colors.length);
  });
});
