import type { FinanceApi } from '#/api/core/finance';

import { ref } from 'vue';

const savedBankAccount = ref<FinanceApi.WithdrawalAccount>();

function replaceSavedBankAccount(value: FinanceApi.WithdrawalAccount | null) {
  savedBankAccount.value = value ?? undefined;
}

export { replaceSavedBankAccount, savedBankAccount };
