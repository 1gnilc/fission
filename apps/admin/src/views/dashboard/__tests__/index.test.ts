/* eslint-disable vue/one-component-per-file -- Inline stubs keep the role-selection contract focused. */

import { mount } from '@vue/test-utils';
import { defineComponent } from 'vue';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import DashboardPage from '../index.vue';

const runtime = vi.hoisted(() => ({
  hasAccessByRoles: vi.fn(),
}));

vi.mock('@vben/access', () => ({
  useAccess: () => ({
    hasAccessByRoles: runtime.hasAccessByRoles,
  }),
}));

vi.mock('@vben/stores', () => ({
  useAccessStore: () => ({ accessCodes: [] }),
  useUserStore: () => ({ userInfo: null }),
}));

const DefaultDashboard = defineComponent({
  name: 'DefaultDashboard',
  template: '<div data-testid="default-dashboard" />',
});
const StatisticsDashboard = defineComponent({
  name: 'StatisticsDashboard',
  template: '<div data-testid="statistics-dashboard" />',
});

function mountPage() {
  return mount(DashboardPage, {
    global: {
      directives: { access: {} },
      stubs: { DefaultDashboard, StatisticsDashboard },
    },
  });
}

describe('dashboard page', () => {
  beforeEach(() => {
    runtime.hasAccessByRoles.mockReset();
  });

  it('loads only the Statistics Dashboard for a statistics viewer', () => {
    runtime.hasAccessByRoles.mockReturnValue(true);

    const wrapper = mountPage();

    expect(wrapper.find('[data-testid="statistics-dashboard"]').exists()).toBe(
      true,
    );
    expect(wrapper.find('[data-testid="default-dashboard"]').exists()).toBe(
      false,
    );
    expect(runtime.hasAccessByRoles).toHaveBeenCalledWith([
      'statistics:viewer',
    ]);
  });

  it('loads only the Default Dashboard without the statistics role', () => {
    runtime.hasAccessByRoles.mockReturnValue(false);

    const wrapper = mountPage();

    expect(wrapper.find('[data-testid="default-dashboard"]').exists()).toBe(
      true,
    );
    expect(wrapper.find('[data-testid="statistics-dashboard"]').exists()).toBe(
      false,
    );
  });
});
