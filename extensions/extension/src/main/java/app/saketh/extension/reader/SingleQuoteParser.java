package app.saketh.extension.reader;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Finds paired single-quoted phrases ('example' and ‘example’) within a single paragraph
 * while ignoring contractions, possessives, leading elisions, and doubled single quotes.
 */
public final class SingleQuoteParser {
    private static final int[] EMPTY = new int[0];
    private static final char STRAIGHT = '\'';
    private static final char LEFT_CURLY = '\u2018';
    private static final char RIGHT_CURLY = '\u2019';

    // Common lowercase English leading-apostrophe contractions/elisions (e.g. 'em, 'tis, 'cause).
    private static final Set<String> LEADING_ELISIONS = new HashSet<>(Arrays.asList(
            "em", "til", "tis", "twas", "twere", "twill", "twould",
            "cause", "bout", "round", "neath", "gainst", "n"
    ));

    private SingleQuoteParser() {}

    /**
     * Returns alternating [openIndex, closeIndex, ...] pairs for valid single-quoted spans.
     * Never crosses paragraph boundaries (newlines).
     */
    public static int[] findPairs(CharSequence text) {
        if (text == null) return EMPTY;
        int len = text.length();
        if (len < 3) return EMPTY;
        if (!hasPotentialOpener(text, len)) return EMPTY;

        int[] result = new int[8];
        int count = 0;

        int pos = 0;
        while (pos < len) {
            int segEnd = nextLineBreak(text, pos, len);
            int i = pos;
            int prevClose = -2;
            while (i < segEnd) {
                char ch = text.charAt(i);
                boolean allowAfterClose = (i == prevClose + 1);
                if (!isOpener(text, i, pos, segEnd, allowAfterClose)) {
                    i++;
                    continue;
                }
                int close = findCloser(text, i, ch, pos, segEnd);
                if (close > i + 1) {
                    if (count + 2 > result.length) {
                        result = Arrays.copyOf(result, result.length * 2);
                    }
                    result[count++] = i;
                    result[count++] = close;
                    prevClose = close;
                    i = close + 1;
                } else {
                    i++;
                }
            }
            pos = segEnd + 1;
        }
        return count == 0 ? EMPTY : Arrays.copyOf(result, count);
    }

    /**
     * Returns true when hiding the opening quote at {@code open} would make preceding sentence
     * or clause punctuation collide directly with the quoted phrase (e.g. {@code smile.'Judging}).
     */
    public static boolean needsSpaceBeforeOpen(CharSequence text, int open) {
        if (text == null || open <= 0 || open >= text.length()) return false;
        char prev = text.charAt(open - 1);
        return prev == '.' || prev == '!' || prev == '?' || prev == ','
                || prev == ';' || prev == ':' || prev == '\u2026';
    }

    /**
     * Returns true when hiding the closing quote at {@code close} would make the quoted phrase
     * collide directly with following text or an opening delimiter (e.g. {@code chessboard.'In}).
     */
    public static boolean needsSpaceAfterClose(CharSequence text, int close) {
        if (text == null || close < 0 || close + 1 >= text.length()) return false;
        char next = text.charAt(close + 1);
        if (Character.isWhitespace(next)) return false;
        if (Character.isLetterOrDigit(next)) return true;
        return next == '"' || next == '\u201c' || next == '(' || next == '[' || next == '{';
    }

    private static boolean hasPotentialOpener(CharSequence text, int len) {
        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            if (c == STRAIGHT || c == LEFT_CURLY) return true;
        }
        return false;
    }

    private static int nextLineBreak(CharSequence text, int start, int len) {
        for (int i = start; i < len; i++) {
            char c = text.charAt(i);
            if (c == '\n' || c == '\r') return i;
        }
        return len;
    }

    private static boolean isSingleQuote(char c) {
        return c == STRAIGHT || c == LEFT_CURLY || c == RIGHT_CURLY;
    }

    private static boolean isOpener(
            CharSequence text, int i, int segStart, int segEnd, boolean allowAfterClose) {
        char c = text.charAt(i);
        if (c != STRAIGHT && c != LEFT_CURLY) return false;
        if (i + 1 >= segEnd) return false;

        char next = text.charAt(i + 1);
        if (Character.isWhitespace(next) || isSingleQuote(next)) return false;

        if (i > segStart) {
            char prev = text.charAt(i - 1);
            if (Character.isLetterOrDigit(prev)) return false;
            if (!allowAfterClose && isSingleQuote(prev)) return false;
        }

        if (c == STRAIGHT && isLeadingElision(text, i, segEnd)) {
            return false;
        }
        return true;
    }

    private static boolean isCloser(CharSequence text, int i, char openChar, int segStart, int segEnd) {
        char c = text.charAt(i);
        if (c != STRAIGHT && c != RIGHT_CURLY) return false;
        if (i <= segStart) return false;

        char prev = text.charAt(i - 1);
        if (Character.isWhitespace(prev) || isSingleQuote(prev)) return false;

        if (i + 1 < segEnd) {
            char next = text.charAt(i + 1);
            if (Character.isLetterOrDigit(next)) {
                // Mid-word contractions/apostrophes have letters or digits on both sides (don't, Arisu's).
                // When preceded by punctuation (chessboard.'In, steal?'Arisu's), it closes the quote
                // despite a missing space.
                if (Character.isLetterOrDigit(prev)) return false;
            } else if (isSingleQuote(next)) {
                // Allow back-to-back quotes ('offender.''I suppose...' or ‘first.’‘second.’) only when
                // the adjacent quote can start a new span (not trailing '' or ''' runs).
                if (next == RIGHT_CURLY || i + 2 >= segEnd) return false;
                char afterNext = text.charAt(i + 2);
                if (Character.isWhitespace(afterNext) || isSingleQuote(afterNext)) return false;
            }
        }
        return true;
    }

    /**
     * Finds the matching closer for an opener at {@code open}.
     * Avoids closing early on an interior trailing possessive (e.g. 'That is James' sword.')
     * when a later valid closer appears before any new opener.
     */
    private static int findCloser(CharSequence text, int open, char openChar, int segStart, int segEnd) {
        for (int j = open + 2; j < segEnd; j++) {
            if (!isCloser(text, j, openChar, segStart, segEnd)) continue;

            if (looksLikeInteriorPossessive(text, open, j, openChar, segStart, segEnd)) {
                continue;
            }
            return j;
        }
        return -1;
    }

    private static boolean looksLikeInteriorPossessive(
            CharSequence text, int open, int j, char openChar, int segStart, int segEnd) {
        // Only possible when closing quote is preceded by 's'/'S' and followed by whitespace.
        char prev = text.charAt(j - 1);
        if (prev != 's' && prev != 'S') return false;
        if (j + 1 >= segEnd || !Character.isWhitespace(text.charAt(j + 1))) return false;
        // Must be part of a word of at least 2 letters before the apostrophe (e.g. James', students').
        if (j - 2 <= open || !Character.isLetter(text.charAt(j - 2))) return false;

        // Look ahead for a later valid closer before any new valid opener.
        for (int k = j + 2; k < segEnd; k++) {
            if (isOpener(text, k, segStart, segEnd, false)) {
                return false;
            }
            if (isCloser(text, k, openChar, segStart, segEnd)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isLeadingElision(CharSequence text, int i, int segEnd) {
        int start = i + 1;
        // Decade shorthand: '80s, '90s, '00s, or two-digit year '99.
        if (start + 1 < segEnd
                && isAsciiDigit(text.charAt(start))
                && isAsciiDigit(text.charAt(start + 1))) {
            int after = start + 2;
            if (after < segEnd && (text.charAt(after) == 's' || text.charAt(after) == 'S')) {
                after++;
            }
            if (after >= segEnd || !Character.isLetterOrDigit(text.charAt(after))) {
                return after >= segEnd || !isSingleQuote(text.charAt(after));
            }
        }

        // Lowercase English elisions like 'em, 'tis, 'cause, 'til — unless immediately closed like 'em'.
        int end = start;
        while (end < segEnd && Character.isLetter(text.charAt(end))) {
            if (end - start >= 8) return false;
            end++;
        }
        if (end == start) return false;
        if (end < segEnd && isSingleQuote(text.charAt(end))) return false;
        if (!Character.isLowerCase(text.charAt(start))) return false;

        String word = text.subSequence(start, end).toString().toLowerCase(java.util.Locale.ROOT);
        return LEADING_ELISIONS.contains(word);
    }

    private static boolean isAsciiDigit(char c) {
        return c >= '0' && c <= '9';
    }
}
