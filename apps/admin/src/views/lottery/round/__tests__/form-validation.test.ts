import type { VbenFormSchema } from '#/adapter/form';

import { shallowMount } from '@vue/test-utils';

import { describe, expect, it, vi } from 'vitest';

import { z } from '#/adapter/form';

import RoundForm from '../modules/form.vue';

const Empty = vi.hoisted(() => () => null);
const fields = vi.hoisted(() => [] as VbenFormSchema[]);

vi.mock('@vben/common-ui', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@vben/common-ui')>();
  return {
    ...actual,
    useVbenDrawer: () => [Empty, {}],
  };
});
vi.mock('#/adapter/form', async (importOriginal) => {
  const actual = await importOriginal<typeof import('#/adapter/form')>();
  return {
    ...actual,
    useVbenForm: (options: { schema: VbenFormSchema[] }) => {
      fields.push(...options.schema);
      return [Empty, {}];
    },
  };
});
vi.mock('#/locales', () => ({ $t: (key: string) => key }));

describe('lottery round number validation', () => {
  it('gives a localized correction when a winning-slot input is cleared', () => {
    fields.length = 0;
    const wrapper = shallowMount(RoundForm);
    const slots = fields.filter((field) =>
      field.fieldName.endsWith('.slotCount'),
    );
    expect(slots).toHaveLength(10);
    for (const field of slots) {
      expect(field.rules).toBeInstanceOf(z.ZodType);
      if (!(field.rules instanceof z.ZodType))
        throw new Error('Missing slot rule');
      for (const value of [null, undefined, 0, 1.5]) {
        const result = field.rules.safeParse(value);
        expect(result.success).toBe(false);
        if (result.success) throw new Error('Invalid slot count accepted');
        expect(result.error.issues[0]?.message).toBe(
          'page.lottery.validation.slotCount',
        );
      }
      expect(field.rules.safeParse(1).success).toBe(true);
    }
    wrapper.unmount();
  });
});
