import { describe, expect, it } from 'vitest';

import {
  isValidRecipientDisplayName,
  isValidRecipientProtocolValue,
} from './recipient-validation';

describe('transfer recipient validation', () => {
  it('补充平面字符按一个 Unicode 码点计长', () => {
    expect(isValidRecipientProtocolValue('🚀'.repeat(191), 191)).toBe(true);
    expect(isValidRecipientProtocolValue('🚀'.repeat(192), 191)).toBe(false);
    expect(isValidRecipientDisplayName('🚀'.repeat(100), 100)).toBe(true);
    expect(isValidRecipientDisplayName('🚀'.repeat(101), 100)).toBe(false);
  });

  it('拒绝边界空白而不改写原始协议值', () => {
    expect(isValidRecipientProtocolValue('', 191)).toBe(false);
    expect(isValidRecipientProtocolValue('044', 191)).toBe(true);
    expect(isValidRecipientProtocolValue(' 044', 191)).toBe(false);
    expect(isValidRecipientProtocolValue('044\n', 191)).toBe(false);
    expect(isValidRecipientProtocolValue(' ', 191)).toBe(false);
  });

  it('展示名称仅允许单个内部 ASCII 空格', () => {
    expect(isValidRecipientDisplayName('', 100)).toBe(false);
    expect(isValidRecipientDisplayName('Access Bank', 100)).toBe(true);
    expect(isValidRecipientDisplayName(' Access Bank', 100)).toBe(false);
    expect(isValidRecipientDisplayName('Access  Bank', 100)).toBe(false);
    expect(isValidRecipientDisplayName('Access\tBank', 100)).toBe(false);
    expect(isValidRecipientDisplayName('Access\u200BBank', 100)).toBe(false);
  });
});
