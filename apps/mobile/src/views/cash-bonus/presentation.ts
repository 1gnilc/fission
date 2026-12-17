import { formatNairaString } from '#/utils/money';

export function formatCashBonus(amount: string, locale: string) {
  return formatNairaString(amount, locale).replace(/\.00$/u, '');
}
