import { get } from '@vben/utils/shared';

export function getPublicRequestErrorMessage(error: unknown) {
  const publicMessage: unknown = get(error, 'response.data.message');
  return typeof publicMessage === 'string' && publicMessage
    ? publicMessage
    : undefined;
}
