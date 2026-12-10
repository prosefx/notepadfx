package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class DirCacheTest {
    @Test void aListingSurvivesARestartAndAChangeIsNoticed(@TempDir Path t) throws Exception {
        DirCache.use(t.resolve("cache/dirs.tsv"));
        var dir = t.resolve("drive/docs");
        var a = List.of(new Dirs.Entry(dir.resolve("acme"), true, false), new Dirs.Entry(dir.resolve("notes.md"), false, false), new Dirs.Entry(dir.resolve("old"), true, true));
        assertTrue(DirCache.put(dir, a));
        assertFalse(DirCache.put(dir, a), "the same listing is no change");
        DirCache.save();
        DirCache.use(t.resolve("cache/dirs.tsv"));
        var back = DirCache.get(dir);
        assertNotNull(back);
        assertEquals(3, back.size());
        assertTrue(back.stream().anyMatch(e -> e.name().equals("old") && e.dir() && e.hidden()));
        assertTrue(DirCache.put(dir, List.of(new Dirs.Entry(dir.resolve("acme"), true, false))));
    }

    @Test void driveAndNetworkPathsAreSlowAndWsinfoCanMarkOthers() {
        assertTrue(Slow.looksSlow("G:\\Shared drives\\Documents\\a"));
        assertTrue(Slow.looksSlow("G:\\My Drive"));
        assertTrue(Slow.looksSlow("\\\\server\\share\\x"));
        assertFalse(Slow.looksSlow("C:\\user\\code"));
        Slow.roots(List.of(Path.of("D:\\Archive")));
        assertTrue(Slow.is(Path.of("D:\\Archive\\x\\y.md")));
        assertFalse(Slow.is(Path.of("D:\\Other\\y.md")));
        Slow.roots(List.of());
    }

    @Test void listingCarriesTheKindOfEachEntry(@TempDir Path t) throws Exception {
        Files.createDirectories(t.resolve("a/b"));
        Files.writeString(t.resolve("a/f.txt"), "x");
        var e = Dirs.list(t.resolve("a"));
        assertEquals(2, e.size());
        assertTrue(e.stream().anyMatch(x -> x.name().equals("b") && x.dir()));
        assertTrue(e.stream().anyMatch(x -> x.name().equals("f.txt") && !x.dir()));
        assertEquals("b", Dirs.sorted(e).get(0).name(), "folders first");
    }
}
