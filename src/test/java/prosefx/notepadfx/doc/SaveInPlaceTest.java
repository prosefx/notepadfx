package prosefx.notepadfx.doc;

import java.nio.channels.FileChannel;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

/** A save writes over the old bytes and then cuts the file to length: the result is exactly the new text, shorter or longer. */
class SaveInPlaceTest {

    static String saved(Path p, String... texts) throws Exception {
        for (var t : texts) try (var c = FileChannel.open(p, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) { Doc.writeInPlace(c, t.getBytes(UTF_8)); }
        return Files.readString(p, UTF_8);
    }

    @Test void shorterLongerAndEmptyTextComeOutExactly(@TempDir Path dir) throws Exception {
        var p = dir.resolve("a.md");
        Files.writeString(p, "a long first version of the note\n");
        assertEquals("short\n", saved(p, "short\n"));
        assertEquals("now longer than before, quite a bit\n", saved(p, "now longer than before, quite a bit\n"));
        assertEquals("", saved(p, ""));
    }

    @Test void aNewFileIsCreated(@TempDir Path dir) throws Exception {
        assertEquals("fresh\n", saved(dir.resolve("new.md"), "fresh\n"));
    }
}
