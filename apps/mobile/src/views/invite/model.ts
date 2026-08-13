const INVITATION_CODE_PATTERN = /^(?!000000$)\d{6}$/;
const STATIC_INVITATION_CODE = '123456';

function resolveInvitationCode(value: unknown) {
  const code = Array.isArray(value) ? value[0] : value;
  return typeof code === 'string' && INVITATION_CODE_PATTERN.test(code)
    ? code
    : STATIC_INVITATION_CODE;
}

export { resolveInvitationCode, STATIC_INVITATION_CODE };
