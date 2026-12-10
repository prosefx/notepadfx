package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class ScratchFilesTest {
    @Test void theLowestFreeNumberIsUsedAgain() {
        assertEquals(1, ScratchFiles.next(List.of()));
        assertEquals(3, ScratchFiles.next(List.of(1, 2, 4)));
        assertEquals(2, ScratchFiles.next(List.of(1, 3)));
    }

    @Test void onlyFilesOfTheScratchFolderAreScratch() {
        assertEquals(7, ScratchFiles.number(ScratchFiles.dir().resolve("scratch___7.md")).getAsInt());
        assertTrue(ScratchFiles.number(ScratchFiles.dailyDir().resolve("scratch___7.md")).isEmpty());
        assertTrue(ScratchFiles.number(ScratchFiles.dir().resolve("notes.md")).isEmpty());
    }

    @Test void aNameIsSuggestedFromTheFirstLine(@TempDir Path tmp) throws Exception {
        var f = Files.writeString(tmp.resolve("s.md"), "\n# Call notes: Sam/Sky?\nmore");
        assertEquals("Call notes_ Sam_Sky_.md", ScratchFiles.suggest(f));
        assertEquals("untitled.md", ScratchFiles.suggest(Files.writeString(tmp.resolve("e.md"), "  \n")));
    }

    @Test void aHintIsTheFirstWordsOfTheText(@TempDir Path tmp) throws Exception {
        assertEquals("Call notes with Sam", ScratchFiles.hint(Files.writeString(tmp.resolve("a.md"), "\n## Call notes with Sam\nmore")));
        assertEquals("", ScratchFiles.hint(Files.writeString(tmp.resolve("b.md"), "")));
    }

    @Test void theSweepRemovesOnlyEmptyFilesThatAreNotOpen(@TempDir Path tmp) throws Exception {
        var empty = Files.writeString(tmp.resolve("scratch___1.md"), " \n");
        var kept = Files.writeString(tmp.resolve("scratch___2.md"), "text");
        var old = Files.writeString(tmp.resolve("scratch___3.md"), "old text");
        var open = Files.writeString(tmp.resolve("scratch___4.md"), "");
        var other = Files.writeString(tmp.resolve("notes.md"), "");
        Files.setLastModifiedTime(old, java.nio.file.attribute.FileTime.from(Instant.now().minus(Duration.ofDays(40))));
        var n = ScratchFiles.sweep(tmp, Set.of(open.toAbsolutePath().normalize()), Instant.now());
        assertEquals(1, n);
        assertFalse(Files.exists(empty));
        assertTrue(Files.exists(old) && Files.exists(kept) && Files.exists(open) && Files.exists(other), "a file with text is never swept, however old");
    }

    @Test void scratchTabsComeFirstByNumberThenDaysNewestFirstThenTheRest() {
        var s2 = ScratchFiles.dir().resolve("scratch___2.md");
        var s10 = ScratchFiles.dir().resolve("scratch___10.md");
        var d1 = Path.of("/j/2026_12_09.md");
        var d2 = Path.of("/j/2026_12_10.md");
        var other = Path.of("/j/zz.md");
        var sorted = new ArrayList<>(List.of(other, d1, s10, d2, s2));
        sorted.sort(TabRows::within);
        assertEquals(List.of(other, d1, s10, d2, s2).size(), sorted.size());
        assertTrue(sorted.indexOf(s2) < sorted.indexOf(s10));
        assertTrue(sorted.indexOf(d2) < sorted.indexOf(d1));
    }
}
