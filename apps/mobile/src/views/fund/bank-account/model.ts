import { reactive } from 'vue';

interface BankAccountDraft {
  accountId?: string;
  accountNumber: string;
  bankCode: string;
  holder: string;
  mode: 'create' | 'edit';
}

interface BankOption {
  code: string;
  name: string;
}

interface SavedBankAccount {
  accountNumber: string;
  bankCode: string;
  holder: string;
  available: boolean;
  bankName: string;
  id: string;
}

const bankOptions = reactive<BankOption[]>([]);
const savedBankAccounts = reactive<SavedBankAccount[]>([]);

const bankAccountDraft = reactive<BankAccountDraft>({
  accountNumber: '',
  bankCode: '',
  holder: '',
  mode: 'create',
});

function resetBankAccountDraft(account?: SavedBankAccount) {
  Object.assign(bankAccountDraft, {
    accountId: account?.id,
    accountNumber: account?.accountNumber ?? '',
    bankCode: account?.bankCode ?? '',
    holder: account?.holder ?? '',
    mode: account ? 'edit' : 'create',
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
