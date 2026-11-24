package prosefx.notepadfx.doc;

import java.nio.file.*;
import java.util.concurrent.*;
import javafx.application.Platform;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/** An open file renamed, moved or deleted: the document follows it or says it is gone, and a save never brings the old file back. */
class MovedFileTest {

    @BeforeAll static void boot() throws Exception {
        System.setProperty("glass.platform", "Headless");
        System.setProperty("prism.order", "sw");
        var ready = new CountDownLatch(1);
        try { Platform.startup(ready::countDown); } catch (IllegalStateException again) { ready.countDown(); }
        ready.await(10, TimeUnit.SECONDS);
    }

    static <T> T fx(Callable<T> c) throws Exception {
        var f = new FutureTask<>(c);
        Platform.runLater(f);
        return f.get(15, TimeUnit.SECONDS);
    }

    @Test void aRenamedFileIsFollowedAndTheOldNameIsNotWrittenAgain(@TempDir Path dir) throws Exception {
        var a = dir.resolve("a.md");
        var b = dir.resolve("b.md");
        Files.writeString(a, "text\n");
        fx(() -> {
            var d = Docs.of(a);
            d.editor().replaceText("text, edited\n");
            Files.move(a, b);
            assertEquals(java.util.List.of(d), Docs.moved(a, b));
            assertEquals(b.toAbsolutePath().normalize(), d.path);
            assertSame(d, Docs.find(b).orElseThrow());
            assertTrue(Docs.find(a).isEmpty());
            d.save();
            Docs.close(d);
            return null;
        });
        assertFalse(Files.exists(a), "the old file came back");
        assertEquals("text, edited\n", Files.readString(b));
    }

    @Test void aMovedFolderTakesItsOpenFilesWithIt(@TempDir Path dir) throws Exception {
        var x = dir.resolve("notes/x.md");
        Files.createDirectories(x.getParent());
        Files.writeString(x, "x\n");
        fx(() -> {
            var d = Docs.of(x);
            Files.move(dir.resolve("notes"), dir.resolve("archive"));
            Docs.moved(dir.resolve("notes"), dir.resolve("archive"));
            assertEquals(dir.resolve("archive/x.md").toAbsolutePath().normalize(), d.path);
            Docs.close(d);
            return null;
        });
    }

    @Test void aDeletedFileIsReportedOnceAndItsTextIsKeptUntilSaved(@TempDir Path dir) throws Exception {
        var p = dir.resolve("gone.md");
        Files.writeString(p, "keep me\n");
        fx(() -> {
            var d = Docs.of(p);
            d.editor();
            Files.delete(p);
            assertEquals(Doc.Disk.DELETED, d.syncFromDisk());
            assertEquals(Doc.Disk.SAME, d.syncFromDisk(), "told once, not on every check");
            assertTrue(d.missing());
            assertEquals("keep me\n", d.text());
            d.save();
            assertFalse(d.missing());
            Docs.close(d);
            return null;
        });
        assertEquals("keep me\n", Files.readString(p));
    }

    @Test void anEditorThatReplacesTheFileIsNotTakenForADelete(@TempDir Path dir) throws Exception {
        var p = dir.resolve("swapped.md");
        Files.writeString(p, "one\n");
        fx(() -> {
            var d = Docs.of(p);
            d.editor();
            var tmp = dir.resolve("swapped.md.tmp");
            Files.writeString(tmp, "two\n");
            Files.setLastModifiedTime(tmp, java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis() + 60_000));
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
            assertEquals(Doc.Disk.RELOADED, d.syncFromDisk());
            assertFalse(d.missing());
            assertEquals("two\n", d.text());
            Docs.close(d);
            return null;
        });
    }
}
