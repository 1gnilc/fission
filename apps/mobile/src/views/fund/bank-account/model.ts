import type { FinanceApi } from '#/api/core/finance';

import { reactive } from 'vue';

interface BankAccountDraft {
  accountId?: string;
  accountHolder: string;
  accountNumber: string;
  mode: 'create' | 'edit';
  paymentBankId: string;
}

type BankOption = Omit<FinanceApi.PaymentBank, 'enabled'>;

type SavedBankAccount = FinanceApi.WithdrawalAccount;

const bankOptions = reactive<BankOption[]>([]);
const savedBankAccounts = reactive<SavedBankAccount[]>([]);

const bankAccountDraft = reactive<BankAccountDraft>({
  accountHolder: '',
  accountNumber: '',
  mode: 'create',
  paymentBankId: '',
});

function resetBankAccountDraft(account?: SavedBankAccount) {
  Object.assign(bankAccountDraft, {
    accountId: account?.id,
    accountHolder: account?.accountHolder ?? '',
    accountNumber: account?.accountNumber ?? '',
    mode: account ? 'edit' : 'create',
    paymentBankId: account?.paymentBankId ?? '',
  });
}

function replaceBankOptions(values: BankOption[]) {
  bankOptions.splice(0, bankOptions.length, ...values);
}

function replaceSavedBankAccounts(values: SavedBankAccount[]) {
  savedBankAccounts.splice(0, savedBankAccounts.length, ...values);
}

export {
  bankAccountDraft,
  bankOptions,
  replaceBankOptions,
  replaceSavedBankAccounts,
  resetBankAccountDraft,
  savedBankAccounts,
};
export type { BankOption, SavedBankAccount };
