import { describe, expect, it } from 'vitest';

import {
  isValidRecipientDisplayName,
  isValidRecipientProtocolValue,
} from './recipient-validation';

describe('transfer recipient validation', () => {
  it('counts supplementary Unicode characters as one code point', () => {
    expect(isValidRecipientProtocolValue('🚀'.repeat(191), 191)).toBe(true);
    expect(isValidRecipientProtocolValue('🚀'.repeat(192), 191)).toBe(false);
    expect(isValidRecipientDisplayName('🚀'.repeat(100), 100)).toBe(true);
    expect(isValidRecipientDisplayName('🚀'.repeat(101), 100)).toBe(false);
  });

  it('rejects boundary whitespace without changing the submitted value', () => {
    expect(isValidRecipientProtocolValue('', 191)).toBe(false);
    expect(isValidRecipientProtocolValue('044', 191)).toBe(true);
    expect(isValidRecipientProtocolValue(' 044', 191)).toBe(false);
    expect(isValidRecipientProtocolValue('044\n', 191)).toBe(false);
    expect(isValidRecipientProtocolValue(' ', 191)).toBe(false);
  });

  it('allows only single internal ASCII spaces in display names', () => {
    expect(isValidRecipientDisplayName('', 100)).toBe(false);
    expect(isValidRecipientDisplayName('Access Bank', 100)).toBe(true);
    expect(isValidRecipientDisplayName(' Access Bank', 100)).toBe(false);
    expect(isValidRecipientDisplayName('Access  Bank', 100)).toBe(false);
    expect(isValidRecipientDisplayName('Access\tBank', 100)).toBe(false);
    expect(isValidRecipientDisplayName('Access\u200BBank', 100)).toBe(false);
  });
});
