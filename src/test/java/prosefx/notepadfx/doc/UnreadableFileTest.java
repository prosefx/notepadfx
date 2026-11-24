package prosefx.notepadfx.doc;

import java.nio.file.*;
import java.util.concurrent.*;
import javafx.application.Platform;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/** A file that cannot be read never becomes the document's text, so nothing can be saved over it. Headless JavaFX. */
class UnreadableFileTest {

    /** "café" in Windows-1252: the é is one byte that is not valid UTF-8. */
    static final byte[] NOT_UTF8 = {'c', 'a', 'f', (byte) 0xE9, '\n'};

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

    @Test void aFileThatIsNotUtf8OpensAsUnreadableAndCannotBeSavedOver(@TempDir Path dir) throws Exception {
        var p = dir.resolve("old.txt");
        Files.write(p, NOT_UTF8);
        fx(() -> {
            var d = Docs.of(p);
            assertEquals("it is not UTF-8 text", d.unreadable());
            assertFalse(d.text().contains("Could not read"), "the error is not the text");
            d.editor().replaceText("typed over it\n");
            var e = assertThrows(java.io.IOException.class, d::save);
            assertTrue(e.getMessage().startsWith("not saved"), e.getMessage());
            Docs.close(d);
            return null;
        });
        assertArrayEquals(NOT_UTF8, Files.readAllBytes(p), "the file is untouched");
    }

    @Test void aFileThatBecomesReadableGetsItsTextOnReload(@TempDir Path dir) throws Exception {
        var p = dir.resolve("later.txt");
        Files.write(p, NOT_UTF8);
        fx(() -> {
            var d = Docs.of(p);
            assertNotNull(d.unreadable());
            Files.writeString(p, "café\n");
            d.reload();
            assertNull(d.unreadable());
            assertEquals("café\n", d.text());
            Docs.close(d);
            return null;
        });
    }

    @Test void aReloadThatFailsKeepsTheTextThatIsShown(@TempDir Path dir) throws Exception {
        var p = dir.resolve("good.txt");
        Files.writeString(p, "kept\n");
        fx(() -> {
            var d = Docs.of(p);
            d.editor();
            Files.write(p, NOT_UTF8);
            assertThrows(java.io.IOException.class, d::reload);
            assertEquals("kept\n", d.text());
            assertNull(d.unreadable());
            Docs.close(d);
            return null;
        });
    }

    @Test void aChangeOnDiskThatCannotBeReadLeavesTheDocumentAlone(@TempDir Path dir) throws Exception {
        var p = dir.resolve("watched.txt");
        Files.writeString(p, "kept\n");
        fx(() -> {
            var d = Docs.of(p);
            d.editor();
            Files.write(p, NOT_UTF8);
            Files.setLastModifiedTime(p, java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis() + 60_000));
            assertEquals(Doc.Disk.SAME, d.syncFromDisk());
            assertEquals("kept\n", d.text());
            assertFalse(d.dirty.get());
            Docs.close(d);
            return null;
        });
    }
}
