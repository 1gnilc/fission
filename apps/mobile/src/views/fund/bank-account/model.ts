import type { FinanceApi } from '#/api/core/finance';

import { reactive, ref } from 'vue';

import { CONTACT_PHONE_LENGTHS } from '@vben/utils/shared';

interface BankAccountDraft {
  accountHolder: string;
  accountNumber: string;
  dialCode: string;
  phone: string;
  paymentBankId: string;
}

type BankOption = FinanceApi.PaymentBank;

type SavedBankAccount = FinanceApi.WithdrawalAccount;

const bankOptions = reactive<BankOption[]>([]);
const savedBankAccount = ref<SavedBankAccount>();

const bankAccountDraft = reactive<BankAccountDraft>({
  accountHolder: '',
  accountNumber: '',
  dialCode: Object.keys(CONTACT_PHONE_LENGTHS)[0] ?? '',
  phone: '',
  paymentBankId: '',
});

function resetBankAccountDraft() {
  Object.assign(bankAccountDraft, {
    accountHolder: '',
    accountNumber: '',
    dialCode: Object.keys(CONTACT_PHONE_LENGTHS)[0] ?? '',
    phone: '',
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
