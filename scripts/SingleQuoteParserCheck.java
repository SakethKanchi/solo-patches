package app.saketh.extension.reader;

// Run with javac/java as in scripts/run_offline_checks.sh. No Android runtime is needed.
public final class SingleQuoteParserCheck {
    public static void main(String[] args) {
        // Basic straight and curly single quotes
        expect("'example'", "*example*");
        expect("\u2018example\u2019", "*example*");
        expect("'What is happening?' he wondered.", "*What is happening?* he wondered.");
        expect("\u2018What is happening?\u2019 he wondered.", "*What is happening?* he wondered.");
        expect("He thought, 'This is bad.'", "He thought, *This is bad.*");
        expect("'A' and '?'", "*A* and *?*");

        // Mixed straight/curly
        expect("\u2018Mixed quote' here.", "*Mixed quote* here.");
        expect("'Mixed quote\u2019 here.", "*Mixed quote* here.");

        // Nested inside double-quoted dialogue
        expect("\"He called me 'weak' yesterday!\"", "\"He called me *weak* yesterday!\"");
        expect("\u201cShe whispered, \u2018Run now.\u2019\u201d", "\u201cShe whispered, *Run now.*\u201d");
        expect("\"'Hello,' she said.\"", "\"*Hello,* she said.\"");

        // Multiple quoted phrases in one paragraph
        expect("'First,' he thought, 'and second.'", "*First,* he thought, *and second.*");
        expect("'Yes' he thought, 'no' she replied.", "*Yes* he thought, *no* she replied.");

        // Missing spaces around quotes (real-world WebNovel formatting)
        expect(
                "'Classmates? They are nothing but a collection of rigid pawns on a chessboard.'In her eyes, the ordinary students were not even qualified to warrant her serious attention. Yet this boy walking away from her...'He really is aloof.'",
                "*Classmates? They are nothing but a collection of rigid pawns on a chessboard.* In her eyes, the ordinary students were not even qualified to warrant her serious attention. Yet this boy walking away from her... *He really is aloof.*"
        );
        expect(
                "'How amusing... is she planning to steal?'Arisu's lips curved into a faint, knowing smile.'Judging by that practiced gait, she is a repeat offender.''I suppose I will play with her a bit later. It just so happens I am in need of a clever little pawn.'",
                "*How amusing... is she planning to steal?* Arisu's lips curved into a faint, knowing smile. *Judging by that practiced gait, she is a repeat offender.* *I suppose I will play with her a bit later. It just so happens I am in need of a clever little pawn.*"
        );
        expect("He thought,'Wait!'She ran.", "He thought, *Wait!* She ran.");
        expect("Trailing ellipsis\u2026'Hello.'\"Hi!\"", "Trailing ellipsis\u2026 *Hello.* \"Hi!\"");
        expect("'Yes''No'", "*Yes* *No*");
        expect("\u2018First.\u2019\u2018Second.\u2019", "*First.* *Second.*");

        // Contractions and mid-word apostrophes must stay untouched
        expect("I don't think it's working, you're right.", "I don't think it's working, you're right.");
        expect("'I can't believe it's already over!'", "*I can't believe it's already over!*");
        expect("We've been here since three o'clock.", "We've been here since three o'clock.");

        // Trailing possessives outside and inside quotes
        expect("James' sword and Alice's shield.", "James' sword and Alice's shield.");
        expect("The students' grades and teachers' notes.", "The students' grades and teachers' notes.");
        expect("'That is James' sword.'", "*That is James' sword.*");
        expect("'The students' grades are out!'", "*The students' grades are out!*");
        expect("'Yes' he said.", "*Yes* he said.");
        expect("'Yes' he thought.'No' she replied.", "*Yes* he thought. *No* she replied.");

        // Leading-apostrophe contractions / decades
        expect("Go get 'em and grab James' sword!", "Go get 'em and grab James' sword!");
        expect("Back in the '90s, 'twas James' favorite.", "Back in the '90s, 'twas James' favorite.");
        expect("'Get 'em!' he shouted.", "*Get 'em!* he shouted.");
        expect("'Cause I said so!'", "*Cause I said so!*");

        // Doubled single quotes (fake double quotes), triple quotes, and trailing double-close stay untouched
        expect("''Hello'' she said.", "''Hello'' she said.");
        expect("Empty '' quotes.", "Empty '' quotes.");
        expect("'''Triple''' quotes.", "'''Triple''' quotes.");
        expect("'Trailing double''", "'Trailing double''");
        expect("'Trailing double'' next.", "'Trailing double'' next.");

        // Unpaired quotes never italicize the rest of the paragraph or cross newlines
        expect("'Unclosed thought without an end.", "'Unclosed thought without an end.");
        expect("'First paragraph\nSecond paragraph'", "'First paragraph\nSecond paragraph'");

        // Brackets and dashes adjacent to quotes must not get spurious spaces
        expect("('Quietly') and \u2014'wait'\u2014 now.", "(*Quietly*) and \u2014*wait*\u2014 now.");

        // Null / short strings
        if (SingleQuoteParser.findPairs(null).length != 0) throw new AssertionError("Null input");
        if (SingleQuoteParser.findPairs("").length != 0) throw new AssertionError("Empty input");
        if (SingleQuoteParser.findPairs("''").length != 0) throw new AssertionError("Empty quotes");

        System.out.println("PASS: single-quote italic parser rules and edge cases");
    }

    private static void expect(String input, String expected) {
        String actual = render(input);
        if (!expected.equals(actual)) {
            throw new AssertionError("Input:    " + input + "\nExpected: " + expected + "\nActual:   " + actual);
        }
    }

    /** Renders parsed pairs using '*' markers and visual spaces matching SingleQuoteStyle. */
    private static String render(String input) {
        int[] pairs = SingleQuoteParser.findPairs(input);
        if (pairs.length == 0) return input;
        StringBuilder out = new StringBuilder(input.length() + pairs.length);
        int cursor = 0;
        for (int i = 0; i < pairs.length; i += 2) {
            int open = pairs[i];
            int close = pairs[i + 1];
            boolean prevAdjacent = i >= 2 && pairs[i - 1] + 1 == open;
            boolean nextAdjacent = i + 2 < pairs.length && pairs[i + 2] == close + 1;
            boolean spaceBeforeOpen = !prevAdjacent && SingleQuoteParser.needsSpaceBeforeOpen(input, open);
            boolean spaceAfterClose = nextAdjacent || SingleQuoteParser.needsSpaceAfterClose(input, close);

            out.append(input, cursor, open);
            if (spaceBeforeOpen) out.append(' ');
            out.append('*');
            out.append(input, open + 1, close);
            out.append('*');
            if (spaceAfterClose) out.append(' ');
            cursor = close + 1;
        }
        out.append(input, cursor, input.length());
        return out.toString();
    }
}
