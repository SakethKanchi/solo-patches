package app.saketh.extension.reader;

import java.util.ArrayList;
import java.util.List;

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

        // Leading-apostrophe contractions / decades
        expect("Go get 'em and grab James' sword!", "Go get 'em and grab James' sword!");
        expect("Back in the '90s, 'twas James' favorite.", "Back in the '90s, 'twas James' favorite.");
        expect("'Get 'em!' he shouted.", "*Get 'em!* he shouted.");
        expect("'Cause I said so!'", "*Cause I said so!*");

        // Doubled single quotes (fake double quotes) and empty quotes stay untouched
        expect("''Hello'' she said.", "''Hello'' she said.");
        expect("Empty '' quotes.", "Empty '' quotes.");

        // Unpaired quotes never italicize the rest of the paragraph or cross newlines
        expect("'Unclosed thought without an end.", "'Unclosed thought without an end.");
        expect("'First paragraph\nSecond paragraph'", "'First paragraph\nSecond paragraph'");

        // Brackets and dashes adjacent to quotes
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

    /** Renders parsed pairs by replacing hidden quotes with '*' markers for readable assertions. */
    private static String render(String input) {
        int[] pairs = SingleQuoteParser.findPairs(input);
        if (pairs.length == 0) return input;
        List<int[]> spans = new ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) {
            spans.add(new int[]{pairs[i], pairs[i + 1]});
        }
        StringBuilder out = new StringBuilder(input.length());
        int cursor = 0;
        for (int[] span : spans) {
            out.append(input, cursor, span[0]);
            out.append('*');
            out.append(input, span[0] + 1, span[1]);
            out.append('*');
            cursor = span[1] + 1;
        }
        out.append(input, cursor, input.length());
        return out.toString();
    }
}
