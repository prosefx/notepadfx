package prosefx.notepadfx.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LineDiffTest {

    @Test void theChangedLinesWithTwoLinesAround() { assertEquals("  b\n  c\n- d\n+ D\n  e\n  f", LineDiff.of("a\nb\nc\nd\ne\nf\ng", "a\nb\nc\nD\ne\nf\ng")); }

    @Test void addedAndRemovedLines() {
        assertEquals("  a\n+ new\n  b", LineDiff.of("a\nb", "a\nnew\nb"));
        assertEquals("  a\n- old\n  b", LineDiff.of("a\nold\nb", "a\nb"));
    }

    @Test void farApartChangesAreShownWithAGapBetween() { assertEquals("- 1\n+ x\n  2\n  3\n...\n  7\n  8\n- 9\n+ y", LineDiff.of("1\n2\n3\n4\n5\n6\n7\n8\n9", "x\n2\n3\n4\n5\n6\n7\n8\ny")); }

    @Test void lineEndingsAreNotADifference() { assertEquals("  a\n- b\n+ c", LineDiff.of("a\r\nb", "a\nc")); }
}
