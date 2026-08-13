import { reactive } from 'vue';

interface BankAccountDraft {
  accountId?: number;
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
  id: number;
}

const bankOptions: BankOption[] = [
  { code: '044', name: 'Access Bank' },
  { code: '063', name: 'Access Bank (Diamond)' },
  { code: '050', name: 'Ecobank Nigeria' },
  { code: '070', name: 'Fidelity Bank' },
  { code: '011', name: 'First Bank of Nigeria' },
  { code: '214', name: 'First City Monument Bank' },
  { code: '058', name: 'Guaranty Trust Bank' },
  { code: '221', name: 'Jaiz Bank' },
  { code: '50211', name: 'Kuda MFB' },
  { code: '50515', name: 'Moniepoint MFB' },
  { code: '999992', name: 'OPay' },
  { code: '999991', name: 'PalmPay' },
  { code: '076', name: 'Polaris Bank' },
  { code: '101', name: 'Providus Bank' },
  { code: '039', name: 'Stanbic IBTC Bank' },
  { code: '232', name: 'Sterling Bank' },
  { code: '100', name: 'SunTrust Bank' },
  { code: '032', name: 'Union Bank of Nigeria' },
  { code: '033', name: 'United Bank for Africa' },
  { code: '215', name: 'Unity Bank' },
  { code: '035', name: 'Wema Bank' },
  { code: '057', name: 'Zenith Bank' },
  { code: '120001', name: '9jaPay Microfinance Bank' },
  { code: '090267', name: 'Kuda Microfinance Bank' },
  { code: '058-GT', name: 'GT BANK' },
  { code: '090551', name: 'FairMoney Microfinance Bank' },
  { code: '090405', name: 'Moniepoint Microfinance Bank' },
  { code: '090110', name: 'VFD Microfinance Bank' },
];

const savedBankAccounts = reactive<SavedBankAccount[]>([
  {
    accountNumber: '5514790707925347',
    bankCode: '232',
    holder: 'Segun Kazeem',
    id: 1,
  },
]);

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

function saveBankAccountDraft() {
  const account = {
    accountNumber: bankAccountDraft.accountNumber.trim(),
    bankCode: bankAccountDraft.bankCode,
    holder: bankAccountDraft.holder.trim(),
  };
  const existingAccount = savedBankAccounts.find(
    ({ id }) => id === bankAccountDraft.accountId,
  );

  if (existingAccount) {
    Object.assign(existingAccount, account);
  } else {
    const nextId = Math.max(0, ...savedBankAccounts.map(({ id }) => id)) + 1;
    savedBankAccounts.push({ ...account, id: nextId });
  }

  resetBankAccountDraft();
}

export {
  bankAccountDraft,
  bankOptions,
  resetBankAccountDraft,
  saveBankAccountDraft,
  savedBankAccounts,
};
export type { BankOption, SavedBankAccount };
