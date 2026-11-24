package prosefx.notepadfx.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Every filter box reads its text the same way: a regex, case ignored; not a regex means plain text, and the box says so. */
class FilterTest {

    @Test void aRegexMatchesAndCaseIsIgnored() {
        var f = Filter.of("note.*md$");
        assertFalse(f.bad());
        assertTrue(f.test().test("C:/x/NOTES-2026.MD"));
        assertFalse(f.test().test("C:/x/notes.txt"));
    }

    @Test void textThatIsNotARegexIsLookedForAsItIsAndMarkedBad() {
        var f = Filter.of("draft (v2");
        assertTrue(f.bad());
        assertTrue(f.test().test("old Draft (v2 copy"));
        assertFalse(f.test().test("draft v2"));
    }

    @Test void anEmptyBoxLetsEverythingThrough() {
        assertNull(Filter.of("  ").pattern());
        assertTrue(Filter.of("").test().test("anything"));
    }
}
