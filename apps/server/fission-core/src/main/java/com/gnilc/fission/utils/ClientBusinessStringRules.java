package com.gnilc.fission.utils;

/** accepted ADR-0022 下客户端业务字符串的无状态格式规则。 */
public final class ClientBusinessStringRules {
    private ClientBusinessStringRules() {
    }

    /** 校验仅使用单个内部 ASCII 空格的 Unicode 展示名称。 */
    public static boolean isCanonicalDisplayName(String value, int maxCodePoints) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        int[] codePoints = value.codePoints().toArray();
        if (codePoints.length > maxCodePoints) {
            return false;
        }
        for (int index = 0; index < codePoints.length; index++) {
            int codePoint = codePoints[index];
            int type = Character.getType(codePoint);
            if (type == Character.CONTROL || type == Character.FORMAT) {
                return false;
            }
            if (Character.isWhitespace(codePoint)
                    && (codePoint != ' '
                    || index == 0
                    || index == codePoints.length - 1
                    || codePoints[index - 1] == ' ')) {
                return false;
            }
        }
        return true;
    }

    /** 判断字符串首尾是否包含 Unicode 空白。 */
    public static boolean hasBoundaryWhitespace(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        int first = value.codePointAt(0);
        int last = value.codePointBefore(value.length());
        return Character.isWhitespace(first) || Character.isWhitespace(last);
    }
}
