package prosefx.notepadfx.ui;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class IconLibraryTest {
    @BeforeAll static void toolkit() {
        try { javafx.application.Platform.startup(() -> { }); } catch (IllegalStateException already) { /* running */ }
    }

    @Test void anIconIsReadFromProjsCacheByUuidAndNothingIsFetched(@TempDir Path t) throws Exception {
        System.setProperty("notepadfx.projIcons", t.toString());
        ImageIO.write(new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB), "png", t.resolve("abc123.png").toFile());
        assertNotNull(IconLibrary.fromCache("abc123", 16));
        assertNull(IconLibrary.fromCache("nothere", 16));
        assertNull(IconLibrary.fromCache("../abc123", 16));
        assertNull(IconLibrary.fromCache(null, 16));
    }

    @Test void theWorkspacesWithoutJsonCarryIconsInsideTheApp() {
        assertNotNull(IconLibrary.builtin("notepadfx-temp", 16));
        assertNotNull(IconLibrary.builtin("fxterm-temp", 16));
        assertNotNull(IconLibrary.builtin("logseq-journals", 16));
        assertNull(IconLibrary.builtin("nothing", 16));
    }
}
