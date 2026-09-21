// Presentation constraints for contact numbers; the Server owns final validation.
// Customer login identities deliberately do not use these national-length rules.
export const CONTACT_PHONE_LENGTHS: Readonly<Record<string, number>> =
  Object.freeze({
    '234': 10,
  });

export function isValidContactPhone(dialCode: string, phone: string) {
  const length = CONTACT_PHONE_LENGTHS[dialCode];
  return (
    length !== undefined && phone.length === length && /^[0-9]+$/.test(phone)
  );
}
