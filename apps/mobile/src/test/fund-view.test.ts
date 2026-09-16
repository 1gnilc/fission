import { enableAutoUnmount, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import FundView from '#/views/fund/index.vue';

vi.mock('#/views/fund/ledger/records.vue', () => ({
  default: {
    name: 'LedgerRecords',
    props: { embedded: Boolean },
    template: '<div />',
  },
}));

enableAutoUnmount(afterEach);

describe('fund view', () => {
  it('composes Ledger records through its embedded interface', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component: FundView, path: '/fund' }],
    });
    await router.push('/fund');
    await router.isReady();
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');

    const wrapper = mount(FundView, {
      global: {
        plugins: [pinia, router, await setupI18n(createApp({}))],
        stubs: { NavBar: true },
      },
    });

    expect(
      wrapper.getComponent({ name: 'LedgerRecords' }).props('embedded'),
    ).toBe(true);
  });
});
