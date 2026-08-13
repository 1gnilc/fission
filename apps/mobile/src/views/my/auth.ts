export const SUPPORTED_DIAL_CODES = ['+234', '+1'] as const;

export type DialCode = (typeof SUPPORTED_DIAL_CODES)[number];
