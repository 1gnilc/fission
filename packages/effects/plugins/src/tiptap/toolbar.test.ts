import * as popup from '@vben-core/popup-ui';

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
      .find((action) => action.customInput?.inputType === 'number');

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

describe('tiptap color selection', () => {
  it('uses the same editable HEX value for presets and equivalent stored colors', () => {
    const editor = new Editor({
      content: '<p>Red</p>',
      extensions: createDefaultTiptapExtensions(),
    });
    const color = createToolbarGroups()
      .flat()
      .find((action) => action.customInput?.inputType === 'color');
    if (!color?.palette || !color.customInput)
      throw new Error('Missing text color control');
    editor.commands.selectAll();
    for (const preset of color.palette.colors) {
      color.palette.apply(editor, preset);
      const current = color.customInput.current(editor).value ?? '';
      expect(current).toMatch(/^#[0-9A-F]{6}$/);
      expect(color.customInput.validate(current)).toBe(true);
    }
    editor.commands.setContent(
      '<p><span style="color:#ff0000">Red</span><span style="color:rgb(255, 0, 0)">Red</span></p>',
    );
    editor.commands.selectAll();
    expect(getTextStyleSelection(editor, 'color')).toEqual({
      mixed: false,
      value: '#FF0000',
    });
    editor.destroy();
  });
});

describe('tiptap link selection', () => {
  it('requires selected text for a new link and changes only the selected part of an existing link', async () => {
    const editor = new Editor({
      content:
        '<p>Before <a href="https://old.example">Selected remainder</a> after</p>',
      extensions: createDefaultTiptapExtensions(),
    });
    const link = createToolbarGroups()
      .flat()
      .find((action) => action.active?.name === 'link');
    if (!link) throw new Error('Missing link control');
    editor.commands.setTextSelection(1);
    expect.soft(link.can?.(editor)).toBe(false);
    editor.commands.setTextSelection({ from: 8, to: 16 });
    expect(link.can?.(editor)).toBe(true);
    const input = vi
      .spyOn(popup, 'prompt')
      .mockResolvedValue('https://new.example');
    try {
      await link.action(editor);
      const html = document.createElement('div');
      html.innerHTML = editor.getHTML();
      expect(
        html.querySelector('a[href="https://new.example"]')?.textContent,
      ).toBe('Selected');
      expect(
        html.querySelector('a[href="https://old.example"]')?.textContent,
      ).toBe(' remainder');
    } finally {
      input.mockRestore();
      editor.destroy();
    }
  });
});
