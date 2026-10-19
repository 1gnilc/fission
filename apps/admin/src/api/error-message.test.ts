import { describe, expect, it } from 'vitest';

import { getPublicRequestErrorMessage } from './error-message';

describe('public request error messages', () => {
  it('reads the public message from a rejected response and excludes diagnostics', () => {
    expect(
      getPublicRequestErrorMessage({
        response: {
          data: {
            message: 'Payment channel is unavailable.',
            error: 'private diagnostic',
          },
        },
      }),
    ).toBe('Payment channel is unavailable.');
    expect(
      getPublicRequestErrorMessage({
        response: { data: { error: 'private diagnostic' } },
      }),
    ).toBeUndefined();
  });
});
