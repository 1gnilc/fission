import { flushPromises, mount } from '@vue/test-utils';

import { VbenTiptap } from '@vben/plugins/tiptap';

import { describe, expect, it, vi } from 'vitest';

describe('tiptap storage HTML contract', () => {
  it('keeps an image URL in the editor and emits only its object key', async () => {
    const wrapper = mount(VbenTiptap, {
      props: {
        imageUpload: { upload: vi.fn() },
        modelValue:
          '<p><img src="https://images.example.test/content/body.png" data-object-key="content/body.png"></p>',
        previewable: false,
        toolbar: false,
      },
    });
    await flushPromises();

    expect(wrapper.get('.ProseMirror img').attributes()).toMatchObject({
      'data-object-key': 'content/body.png',
      src: 'https://images.example.test/content/body.png',
    });

    const updates = wrapper.emitted<string[]>('update:modelValue');
    expect(updates).toHaveLength(1);
    expect(updates?.[0]?.[0]).toContain('data-object-key="content/body.png"');
    expect(updates?.[0]?.[0]).not.toContain('src=');
  });

  it('preserves a URL image when managed upload is not configured', async () => {
    const wrapper = mount(VbenTiptap, {
      props: {
        modelValue:
          '<p><img src="https://images.example.test/content/external.png"></p>',
        previewable: false,
        toolbar: false,
      },
    });
    await flushPromises();

    expect(wrapper.get('.ProseMirror img').attributes('src')).toBe(
      'https://images.example.test/content/external.png',
    );
    expect(wrapper.emitted<string[]>('update:modelValue')?.[0]?.[0]).toContain(
      'src="https://images.example.test/content/external.png"',
    );
  });
});
