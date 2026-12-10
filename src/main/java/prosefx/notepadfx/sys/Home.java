package prosefx.notepadfx.sys;

import java.nio.file.*;

public final class Home {
    static final Path DIR = System.getenv("NOTEPADFX_HOME") != null
        ? Path.of(System.getenv("NOTEPADFX_HOME"))
        : Path.of(System.getProperty("user.home"), "prosefx", "notepadfx");

    private static volatile boolean made;

    /** The folder, made on the first call only (it was a file system call per call, and it is asked for each time a file's project is looked up). */
    public static Path dir() {
        if (!made) {
            try { Files.createDirectories(DIR); } catch (Exception e) { throw new RuntimeException(e); }
            made = true;
        }
        return DIR;
    }

    private Home() {}
}
