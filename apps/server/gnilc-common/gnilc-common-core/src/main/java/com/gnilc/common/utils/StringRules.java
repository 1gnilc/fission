package com.gnilc.common.utils;

/** Stateless string format checks that leave the input unchanged. */
public final class StringRules {
    private StringRules() {
    }

    /**
     * Checks non-empty text within the code-point limit, allowing only single internal
     * ASCII spaces among characters recognized by {@link Character#isWhitespace(int)}.
     * Control and format characters are rejected. Other characters, including non-breaking
     * spaces not recognized by that predicate, are accepted.
     */
    public static boolean isSingleSpacedText(String value, int maxCodePoints) {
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

    /**
     * Checks whether either edge is whitespace according to {@link Character#isWhitespace(int)}.
     * Returns false for null or empty input.
     */
    public static boolean hasEdgeWhitespace(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        int first = value.codePointAt(0);
        int last = value.codePointBefore(value.length());
        return Character.isWhitespace(first) || Character.isWhitespace(last);
    }
}
