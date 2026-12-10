package prosefx.notepadfx.ui;

import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Folders that are slow to read (Google Drive shared drives, network shares, or whatever a workspace's wsinfo.json marks {@code "slow": true}).
 * Their listings are shown from the cache at once and read again in the background, so opening notepadfx never waits for them.
 */
final class Slow {
    private static final Set<Path> ROOTS = ConcurrentHashMap.newKeySet();

    /** The workspace folders marked slow in their wsinfo.json; replaced each time the catalog is worked out. */
    static void roots(Iterable<Path> marked) {
        ROOTS.clear();
        marked.forEach(p -> ROOTS.add(p.toAbsolutePath().normalize()));
    }

    static boolean is(Path p) {
        var d = p.toAbsolutePath().normalize();
        for (var r : ROOTS) if (d.startsWith(r)) return true;
        return looksSlow(d.toString());
    }

    /** A Drive for desktop shared or personal drive, or a network share, by its path. */
    static boolean looksSlow(String path) {
        var s = path.replace('/', '\\');
        return s.startsWith("\\\\") || s.contains("\\Shared drives\\") || s.endsWith("\\Shared drives") || s.contains("\\My Drive\\") || s.endsWith("\\My Drive");
    }

    private Slow() {}
}
