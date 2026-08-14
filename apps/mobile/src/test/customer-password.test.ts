import { describe, expect, it } from 'vitest';

import { isValidCustomerPassword } from '#/views/my/password';

describe('customer password rule', () => {
  it('counts Unicode code points and character categories like the backend', () => {
    expect(isValidCustomerPassword('Ää12345#')).toBe(true);
    expect(isValidCustomerPassword(`A1#${'😀'.repeat(61)}`)).toBe(true);
    expect(isValidCustomerPassword(`A1#${'😀'.repeat(62)}`)).toBe(false);
    expect(isValidCustomerPassword('ÄÄ123456')).toBe(false);
    expect(isValidCustomerPassword('Ää1234 #')).toBe(false);
  });
});
