import type { FinanceApi } from '#/api/core/finance';

import { reactive, ref } from 'vue';

interface BankAccountDraft {
  accountHolder: string;
  accountNumber: string;
  paymentBankId: string;
}

type BankOption = FinanceApi.PaymentBank;

type SavedBankAccount = FinanceApi.WithdrawalAccount;

const bankOptions = reactive<BankOption[]>([]);
const savedBankAccount = ref<SavedBankAccount>();

const bankAccountDraft = reactive<BankAccountDraft>({
  accountHolder: '',
  accountNumber: '',
  paymentBankId: '',
});

function resetBankAccountDraft() {
  Object.assign(bankAccountDraft, {
    accountHolder: '',
    accountNumber: '',
    paymentBankId: '',
  });
}

function replaceBankOptions(values: BankOption[]) {
  bankOptions.splice(0, bankOptions.length, ...values);
}

function appendBankOptions(values: BankOption[]) {
  bankOptions.push(...values);
}

function replaceSavedBankAccount(value: null | SavedBankAccount) {
  savedBankAccount.value = value ?? undefined;
}

export {
  appendBankOptions,
  bankAccountDraft,
  bankOptions,
  replaceBankOptions,
  replaceSavedBankAccount,
  resetBankAccountDraft,
  savedBankAccount,
};
export type { BankOption, SavedBankAccount };
