package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class NewFilesTest {
    @Test void theNextSlotFollowsTheHighestUsedAndSkipsTheLogs() {
        assertEquals("01", NewFiles.nextSlot(List.of("00")));
        assertEquals("03", NewFiles.nextSlot(List.of("00", "01", "02", "ZZ")));
        assertEquals("0A", NewFiles.nextSlot(List.of("09")));
        assertEquals("0J", NewFiles.nextSlot(List.of("0H")));
        assertEquals("10", NewFiles.nextSlot(List.of("0Z")));
    }

    @Test void aTypedNameBecomesASafeFileNameAndGetsMdWhenItHasNoExtension() {
        assertEquals("notes.md", NewFiles.fileName(" notes "));
        assertEquals("a_b.txt", NewFiles.fileName("a/b.txt"));
    }

    @Test void aFileInAFolderWithoutProjJsonBelongsToThatFolderByName(@TempDir Path tmp) throws Exception {
        var dir = Files.createDirectories(tmp.resolve("holiday plans"));
        ProjectInfo.forget();
        var p = ProjectInfo.of(dir.resolve("a.md"));
        assertEquals("holiday plans", p.name());
        assertEquals(dir.toAbsolutePath().normalize(), p.dir());
        assertEquals(p, ProjectInfo.of(dir.resolve("b.txt")));
    }

    @Test void aFileInAPrpFolderWithoutProjJsonBelongsToTheFolderAboveIt(@TempDir Path tmp) throws Exception {
        var prp = Files.createDirectories(tmp.resolve("old project/prp"));
        ProjectInfo.forget();
        assertEquals("old project", ProjectInfo.of(prp.resolve("000100-x.md")).name());
    }

    @Test void scratchFilesFormTheScratchGroup() {
        var p = ProjectInfo.of(ScratchFiles.dir().resolve("scratch___1.md"));
        assertEquals("Scratch", p.name());
    }
}
