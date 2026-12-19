package maktaba;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TextTest {
    @Test
    void tokensFoldStopAndStem() {
        assertEquals(List.of("library", "kampala", "book"), Text.tokens("The Libraries of Kampala, and the BOOKS!"));
    }

    @Test
    void tokensDropShortAndLong() {
        assertEquals(List.of("ok"), Text.tokens("a b ok " + "x".repeat(50)));
    }

    @Test
    void stemIsConsistent() {
        assertEquals("index", Text.stem("indexes"));
        assertEquals("index", Text.stem("index"));
        assertEquals("box", Text.stem("boxes"));
        assertEquals("library", Text.stem("libraries"));
        assertEquals("page", Text.stem("pages"));
        assertEquals("class", Text.stem("class")); // "ss" is not a plural
        assertEquals("runn", Text.stem("running"));
        assertEquals("index", Text.stem("indexed"));
    }

    @Test
    void termCounts() {
        Text.TermCounts tc = Text.termCounts("trees and big trees, tree"); // "and" is a stop word
        assertEquals(Map.of("tree", 3, "big", 1), tc.counts());
        assertEquals(4, tc.length());
    }

    @Test
    void unicodeWords() {
        assertEquals(List.of("café", "naïve", "2026"), Text.tokens("Café naïve 2026"));
    }

    @Test
    void foldsLikePython() {
        assertEquals("strasse", Text.fold("STRAẞE"));
        assertEquals("file", Text.fold("ﬁle"));    // the PDF ligature becomes two letters
        assertEquals("bakır", Text.fold("bakır")); // Turkish dotless ı stays itself
        assertEquals("οδοσ", Text.fold("ΟΔΟΣ")); // no final-sigma special case
    }

    @Test
    void wordsAndLinesLikePython() {
        assertEquals(List.of("a", "b", "c"), Text.words(" a b\tc\n"));
        assertEquals(List.of("one", "two", "", "three"), Text.lines("one\r\ntwo\n\nthree"));
    }
}
