import { mount } from '@vue/test-utils';

import { Button, Popup } from 'vant';
import { describe, expect, it } from 'vitest';

import NoticeDialog from '#/views/components/notice/index.vue';

const richText = `<p><span style="color: rgb(192, 0, 0);">Important update</span></p><p><a href="https://example.test/support" target="_self">Support</a></p>`;

describe('notice dialog', () => {
  it('renders externally supplied rich text and closes through v-model', async () => {
    const wrapper = mount(NoticeDialog, {
      props: {
        closeText: 'Close',
        confirmText: 'Got it',
        content: richText,
        modelValue: true,
        title: 'Notice',
      },
    });

    const popup = wrapper.findComponent(Popup);
    expect(popup.props('show')).toBe(true);
    expect(popup.props('closeOnClickOverlay')).toBe(false);

    const content = wrapper.get('.notice-dialog__content');
    const link = content.get('a');
    expect(link.attributes()).toMatchObject({
      href: 'https://example.test/support',
      target: '_self',
    });
    expect(content.get('span').attributes('style')).toContain(
      'color: rgb(192, 0, 0)',
    );
    expect(content.text()).toContain('Important update');

    await wrapper.get('.notice-dialog__close').trigger('click');
    await wrapper.findComponent(Button).trigger('click');

    expect(wrapper.emitted('update:modelValue')).toEqual([[false], [false]]);
    expect(wrapper.emitted('acknowledge')).toEqual([[], []]);
  });
});
