/** 客户端登录和注册可选择的电话区号，包含显示使用的加号。 */
export const SUPPORTED_DIAL_CODES = ['+234', '+1'] as const;

/** 客户注册或登录可选择的电话区号，界面值包含前导 +。 */
export type DialCode = (typeof SUPPORTED_DIAL_CODES)[number];
