import { mount } from '@vue/test-utils';

import { Button, Popup } from 'vant';
import { describe, expect, it } from 'vitest';

import NoticeDialog from '#/views/components/notice/index.vue';

const richText = `<p><span style="color: rgb(192, 0, 0);"><strong>Welcome to Fission!<br><br>Please join our official channel to learn more about earning opportunities and exclusive benefits:<br><br><a href="https://t.me/+s_7q7ZCmhQdmZGZk" target="_self">https://t.me/+s_7q7ZCmhQdmZGZk</a></strong><br><br><strong>Customer service Telegram:&nbsp;<a href="https://t.me/Novum009" target="_self">https://t.me/Novum009</a><br></strong></span></p><p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;"></span></strong></span></p><p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;"><br></span></strong></span></p><p><span style="text-wrap-mode: nowrap;"></span></p><p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;">VIP1: Deposit 3,000 Naira, earn 1,150 Naira daily.</span></strong></span></p><p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;"><br></span></strong></span></p><p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;">VIP2: Deposit 10,000 Naira, earn 3,333 Naira daily.</span></strong></span></p><p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;"><br></span></strong></span></p><p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;">VIP3: Deposit 30,000 Naira, earn 11,111 Naira daily.</span></strong></span></p><p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;"><br></span></strong></span></p><p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;">The final interpretation right belongs to this company.</span></strong></span></p><p style="white-space: normal;"><br></p><p><span style="text-wrap-mode: nowrap;"></span><br></p><p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;"></span></strong></span><br></p><p style="white-space: normal;"><strong style="color: rgb(0, 176, 240); white-space: normal;"></strong><br></p>`;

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
    expect(content.findAll('p')).toHaveLength(15);
    expect(
      content.findAll('a').map((link) => link.attributes('target')),
    ).toEqual(['_self', '_self']);
    expect(content.get('span').attributes('style')).toContain(
      'color: rgb(192, 0, 0)',
    );
    expect(content.text()).toContain(
      'VIP3: Deposit 30,000 Naira, earn 11,111 Naira daily.',
    );
    expect(content.text()).toContain(
      'The final interpretation right belongs to this company.',
    );

    await wrapper.get('.notice-dialog__close').trigger('click');
    await wrapper.findComponent(Button).trigger('click');

    expect(wrapper.emitted('update:modelValue')).toEqual([[false], [false]]);
    expect(wrapper.emitted('acknowledge')).toEqual([[], []]);
  });
});
