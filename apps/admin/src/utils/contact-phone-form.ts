import type { VbenFormSchema } from '#/adapter/form';

import { CONTACT_PHONE_LENGTHS, isValidContactPhone } from '@vben/utils/shared';

import { z } from '#/adapter/form';
import { $t } from '#/locales';

export function contactPhoneFields<
  T extends { dialCode: string; phone: string },
>(): VbenFormSchema<T>[] {
  return [
    {
      component: 'Select',
      componentProps: {
        options: Object.keys(CONTACT_PHONE_LENGTHS).map((code) => ({
          label: `+${code}`,
          value: code,
        })),
      },
      fieldName: 'dialCode',
      label: $t('page.finance.fields.dialCode'),
      rules: z
        .string()
        .refine((value) => typeof CONTACT_PHONE_LENGTHS[value] === 'number', {
          message: $t('page.finance.withdrawal.phoneInvalid'),
        }),
    },
    {
      component: 'Input',
      fieldName: 'phone',
      label: $t('page.finance.withdrawal.recipientPhone'),
      dependencies: {
        triggerFields: ['dialCode'],
        rules: (values) =>
          z
            .string()
            .refine(
              (value) => isValidContactPhone(values.dialCode ?? '', value),
              {
                message: $t('page.finance.withdrawal.phoneInvalid'),
              },
            ),
      },
    },
  ];
}
