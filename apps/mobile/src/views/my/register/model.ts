import type { DialCode } from '#/views/my/auth';

import { reactive } from 'vue';

/** 邀请注册表单草稿，确认密码仅参与本地一致性校验。 */
interface RegistrationForm {
  /** 再次输入的新登录密码，不发送给服务端。 */
  confirmation: string;
  /** 六位数字邀请码草稿，保留前导零。 */
  inviteCode: string;
  /** 新登录密码，提交时按客户密码规则验证。 */
  password: string;
  /** 所选区号下的本地手机号草稿。 */
  phone: string;
}

/** 邀请注册流程的临时草稿；访问隐私政策时保留，正常退出或重新开始时重置。 */
interface RegistrationDraft {
  /** 是否已勾选同意隐私政策。 */
  agreed: boolean;
  /** 包含 + 的所选国际区号，默认 +234。 */
  dialCode: DialCode;
  /** 尚未提交的注册字段。 */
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

/** 仅从隐私政策返回时接续一次原草稿；普通进入重新初始化，避免登录密码长期留在跨页状态。 */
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
