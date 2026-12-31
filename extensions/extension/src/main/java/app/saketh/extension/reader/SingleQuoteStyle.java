package app.saketh.extension.reader;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Spannable;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.text.style.StyleSpan;
import app.saketh.extension.controls.PatchSettings;

/**
 * Visually hides paired single quotes ('example' and ‘example’) and renders their
 * content in italic while preserving character offsets for reader highlights and selection.
 */
public final class SingleQuoteStyle {
    private SingleQuoteStyle() {}

    public static void apply(Spannable text) {
        if (text == null || !PatchSettings.italicSingleQuotes()) return;
        int len = text.length();
        if (len < 3) return;
        if (text.getSpans(0, len, HiddenQuoteSpan.class).length > 0) return;

        int[] pairs = SingleQuoteParser.findPairs(text);
        for (int i = 0; i < pairs.length; i += 2) {
            int open = pairs[i];
            int close = pairs[i + 1];
            boolean prevAdjacent = i >= 2 && pairs[i - 1] + 1 == open;
            boolean nextAdjacent = i + 2 < pairs.length && pairs[i + 2] == close + 1;
            boolean spaceBeforeOpen = !prevAdjacent && SingleQuoteParser.needsSpaceBeforeOpen(text, open);
            boolean spaceAfterClose = nextAdjacent || SingleQuoteParser.needsSpaceAfterClose(text, close);

            text.setSpan(new HiddenQuoteSpan(spaceBeforeOpen), open, open + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.setSpan(new StyleSpan(Typeface.ITALIC), open + 1, close, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.setSpan(new HiddenQuoteSpan(spaceAfterClose), close, close + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private static final class HiddenQuoteSpan extends ReplacementSpan {
        private final boolean insertSpace;

        HiddenQuoteSpan(boolean insertSpace) {
            this.insertSpace = insertSpace;
        }

        @Override
        public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            if (fm != null && paint != null) {
                paint.getFontMetricsInt(fm);
            }
            if (!insertSpace || paint == null) {
                return 0;
            }
            return Math.max(1, Math.round(paint.measureText(" ")));
        }

        @Override
        public void draw(Canvas canvas, CharSequence text, int start, int end,
                float x, int top, int y, int bottom, Paint paint) {
            // Intentionally empty: hides the quote mark (optionally leaving a space width)
            // without shifting character indices.
        }
    }
}
