package prosefx.notepadfx.ui;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;

/**
 * A folder's entries with what each is (folder or file, hidden) taken from the listing itself: on Windows the directory scan already carries those
 * attributes, so no further call is made per entry. Asking {@code Files.isDirectory} of each entry costs a call to the file system each, which on a
 * network or Google Drive folder with hundreds of entries took half a minute.
 */
final class Dirs {
    record Entry(Path path, boolean dir, boolean hidden) {
        String name() { return path.getFileName().toString(); }
    }

    static List<Entry> list(Path dir) {
        var out = new ArrayList<Entry>();
        try {
            Files.walkFileTree(dir, EnumSet.noneOf(FileVisitOption.class), 1, new SimpleFileVisitor<>() {
                @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                    var hidden = a instanceof DosFileAttributes d && d.isHidden() || f.getFileName().toString().startsWith(".");
                    out.add(new Entry(f, a.isDirectory(), hidden));
                    return FileVisitResult.CONTINUE;
                }
                @Override public FileVisitResult visitFileFailed(Path f, IOException e) { return FileVisitResult.CONTINUE; }
                @Override public FileVisitResult postVisitDirectory(Path d, IOException e) { return FileVisitResult.CONTINUE; }
            });
        } catch (IOException | RuntimeException e) { /* an unreadable folder is an empty one */ }
        return out;
    }

    /** Folders first, then files, each alphabetical without regard to case. */
    static List<Entry> sorted(List<Entry> entries) {
        var copy = new ArrayList<>(entries);
        copy.sort(Comparator.comparing((Entry e) -> !e.dir()).thenComparing(e -> e.name().toLowerCase(Locale.ROOT)));
        return copy;
    }

    private Dirs() {}
}
