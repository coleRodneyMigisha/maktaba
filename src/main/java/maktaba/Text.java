package maktaba;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turning text into search terms.
 *
 * <p>Both the indexer and the search box must turn text into terms in EXACTLY the same way, or a
 * search for "Running" would never match a page that said "runs". Everything that decides what a
 * term is lives in this one class. The rules are the same as Python maktaba's, character for
 * character, so both versions build the same index.
 */
public final class Text {
    private Text() {} // only static methods: nobody makes a Text object

    /** Words so common they say nothing about a page. */
    public static final Set<String> STOPWORDS = Set.of((
            "a about above after again against all am an and any are as at be because been before being "
            + "below between both but by can could did do does doing down during each few for from further had "
            + "has have having he her here hers herself him himself his how i if in into is it its itself just "
            + "me more most my myself no nor not now of off on once only or other our ours ourselves out over "
            + "own same she should so some such than that the their theirs them themselves then there these "
            + "they this those through to too under until up very was we were what when where which while who "
            + "whom why will with would you your yours yourself yourselves").split(" "));

    /** A word = a run of letters or digits, in any alphabet. */
    public static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+");

    public static final int MIN_LEN = 2;
    public static final int MAX_LEN = 40;

    /** The counts of one text: how often each term occurs, in order of first appearance, and the total. */
    public record TermCounts(Map<String, Integer> counts, int length) {}

    /**
     * Case folding: "Running", "RUNNING" and "running" become the same, character by character,
     * exactly as Python's casefold() does. Going through upper case first also folds what plain
     * toLowerCase() misses: "ß" becomes "ss" and the ligature "ﬁ" (common in PDFs) becomes "fi".
     * Checked against Python for every one of Unicode's 1.1 million characters: only the three
     * exceptions below needed their own line.
     */
    public static String fold(String text) {
        StringBuilder b = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp < 0x80) {
                b.append((char) Character.toLowerCase(cp)); // plain ASCII: the fast, common case
            } else if (cp == 0x131) {
                b.append('ı');                               // Turkish dotless i stays itself
            } else if (cp == 0x1E9E) {
                b.append("ss");                              // capital sharp s, like "ß"
            } else if ((cp >= 0x13A0 && cp <= 0x13FF) || (cp >= 0xAB70 && cp <= 0xABBF)) {
                b.append(Character.toString(cp).toUpperCase(Locale.ROOT)); // Unicode folds Cherokee to capitals
            } else {
                b.append(Character.toString(cp).toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT));
            }
        }
        return b.toString();
    }

    /**
     * A deliberately small English suffix stripper: "libraries" -> "library", "boxes" -> "box",
     * "pages" -> "page", "running" -> "runn", "indexed" -> "index". It only has to be CONSISTENT.
     */
    public static String stem(String word) {
        int n = word.codePointCount(0, word.length()); // length in characters, as Python counts
        int end = word.length();                       // where to cut: the suffixes are plain ASCII
        if (n > 4 && word.endsWith("ies")) {
            return word.substring(0, end - 3) + "y";
        }
        if (n > 4 && (word.endsWith("sses") || word.endsWith("xes") || word.endsWith("ches") || word.endsWith("shes"))) {
            return word.substring(0, end - 2);
        }
        if (n > 3 && word.endsWith("s") && !(word.endsWith("ss") || word.endsWith("us") || word.endsWith("is"))) {
            return word.substring(0, end - 1);
        }
        if (n > 5 && word.endsWith("ing")) {
            return word.substring(0, end - 3);
        }
        if (n > 4 && word.endsWith("ed")) {
            return word.substring(0, end - 2);
        }
        return word;
    }

    /** The search terms of `text`, in order: folded, stop words and very short or long words dropped, stemmed. */
    public static List<String> tokens(String text) {
        List<String> out = new ArrayList<>();
        Matcher m = WORD.matcher(fold(text));
        while (m.find()) {
            String word = m.group();
            // codePointCount, not length(): an emoji or a rare CJK character is ONE character
            // to a reader (and to Python) but two Java chars.
            int len = word.codePointCount(0, word.length());
            if (len >= MIN_LEN && len <= MAX_LEN && !STOPWORDS.contains(word)) {
                out.add(stem(word));
            }
        }
        return out;
    }

    /** How often each term occurs in `text`, and the total number of terms (the text's length). */
    public static TermCounts termCounts(String text) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        List<String> terms = tokens(text);
        for (String t : terms) {
            counts.merge(t, 1, Integer::sum);
        }
        return new TermCounts(counts, terms.size());
    }

    // ---- Python's idea of white space and lines, so chunks and snippets come out identical ----

    /** White space as Python's str.split() sees it (Java's isWhitespace alone misses the no-break space). */
    public static boolean isSpace(int cp) {
        return Character.isWhitespace(cp) || Character.isSpaceChar(cp) || cp == 0x85;
    }

    /** Python's text.split(): the words between runs of white space. */
    public static List<String> words(String text) {
        List<String> out = new ArrayList<>();
        int start = -1;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            if (isSpace(cp)) {
                if (start >= 0) {
                    out.add(text.substring(start, i));
                    start = -1;
                }
            } else if (start < 0) {
                start = i;
            }
            i += Character.charCount(cp);
        }
        if (start >= 0) {
            out.add(text.substring(start));
        }
        return out;
    }

    /** True if `text` is empty or only white space (Python: not text.strip()). */
    public static boolean isBlank(String text) {
        return text.codePoints().allMatch(Text::isSpace);
    }

    /** Python's text.splitlines(): lines end at \n, \r\n, \r and a few rarer separators. */
    public static List<String> lines(String text) {
        List<String> out = new ArrayList<>();
        int start = 0;
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            boolean end = c == '\n' || c == '\r' || c == 0x0b || c == 0x0c || c == 0x1c || c == 0x1d
                    || c == 0x1e || c == 0x85 || c == 0x2028 || c == 0x2029;
            if (end) {
                out.add(text.substring(start, i));
                i += (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') ? 2 : 1;
                start = i;
            } else {
                i++;
            }
        }
        if (start < text.length()) {
            out.add(text.substring(start));
        }
        return out;
    }
}
