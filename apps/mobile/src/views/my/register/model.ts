import type { DialCode } from '#/views/my/auth';

import { reactive } from 'vue';

interface RegistrationForm {
  confirmation: string;
  inviteCode: string;
  password: string;
  phone: string;
}

interface RegistrationDraft {
  agreed: boolean;
  dialCode: DialCode;
  form: RegistrationForm;
}

const registrationDraft = reactive<RegistrationDraft>({
  agreed: false,
  dialCode: '+234',
  form: {
    confirmation: '',
    inviteCode: '',
    password: '',
    phone: '',
  },
});
let retainedForPrivacyPolicy = false;

function discardRetainedRegistrationDraft() {
  if (retainedForPrivacyPolicy) resetRegistrationDraft();
}

function initializeRegistrationDraft(inviteCode: string) {
  if (retainedForPrivacyPolicy) {
    retainedForPrivacyPolicy = false;
    return;
  }
  resetRegistrationDraft(inviteCode);
}

function resetRegistrationDraft(inviteCode = '') {
  registrationDraft.agreed = false;
  registrationDraft.dialCode = '+234';
  Object.assign(registrationDraft.form, {
    confirmation: '',
    inviteCode,
    password: '',
    phone: '',
  });
  retainedForPrivacyPolicy = false;
}

function retainRegistrationDraftForPrivacyPolicy() {
  retainedForPrivacyPolicy = true;
}

export {
  discardRetainedRegistrationDraft,
  initializeRegistrationDraft,
  registrationDraft,
  resetRegistrationDraft,
  retainRegistrationDraftForPrivacyPolicy,
};
