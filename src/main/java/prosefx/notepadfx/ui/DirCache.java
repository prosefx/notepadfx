package prosefx.notepadfx.ui;

import prosefx.notepadfx.sys.Home;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The last known entries of slow folders, kept in memory and in one file (cache/dirs.tsv in notepadfx's own folder), so that a tree or a list of
 * projects can be drawn before the folder has been read. One line per folder: its path, then each entry as a letter (D folder, F file, H hidden
 * folder, G hidden file) followed by its name, all separated by tabs.
 */
final class DirCache {
    private static final Map<Path, List<Dirs.Entry>> MAP = new ConcurrentHashMap<>();
    private static final int MAX_DIRS = 4000;
    private static volatile boolean loaded;
    private static volatile Path file;

    static Path file() { return file != null ? file : Home.dir().resolve("cache").resolve("dirs.tsv"); }

    static void use(Path f) { file = f; MAP.clear(); loaded = false; }

    static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try {
            for (var line : Files.readAllLines(file(), StandardCharsets.UTF_8)) {
                var p = line.split("\t");
                if (p.length < 1) continue;
                var dir = Path.of(p[0]);
                var entries = new ArrayList<Dirs.Entry>();
                for (var i = 1; i < p.length; i++) {
                    if (p[i].length() < 2) continue;
                    var k = p[i].charAt(0);
                    entries.add(new Dirs.Entry(dir.resolve(p[i].substring(1)), k == 'D' || k == 'H', k == 'H' || k == 'G'));
                }
                MAP.put(dir, entries);
            }
        } catch (Exception e) { /* no cache yet, or one that cannot be read: the folders are read afresh */ }
    }

    static List<Dirs.Entry> get(Path dir) {
        load();
        return MAP.get(dir.toAbsolutePath().normalize());
    }

    /** Remembers what was read; true when it differs from what was known. */
    static boolean put(Path dir, List<Dirs.Entry> entries) {
        load();
        var key = dir.toAbsolutePath().normalize();
        var old = MAP.put(key, List.copyOf(entries));
        var changed = old == null || !same(old, entries);
        if (changed) saveSoon();
        return changed;
    }

    private static final java.util.concurrent.atomic.AtomicBoolean PENDING = new java.util.concurrent.atomic.AtomicBoolean();

    /** One save, two seconds after the last change, off the UI thread. */
    private static void saveSoon() {
        if (!PENDING.compareAndSet(false, true)) return;
        Thread.ofVirtual().start(() -> {
            try { Thread.sleep(2000); } catch (InterruptedException e) { return; }
            PENDING.set(false);
            save();
        });
    }

    static boolean same(List<Dirs.Entry> a, List<Dirs.Entry> b) {
        if (a.size() != b.size()) return false;
        var x = new HashSet<>(a);
        return x.equals(new HashSet<>(b));
    }

    static synchronized void save() {
        if (!loaded) return;
        try {
            Files.createDirectories(file().getParent());
            var out = new StringBuilder();
            var n = 0;
            for (var e : MAP.entrySet()) {
                if (n++ >= MAX_DIRS) break;
                out.append(e.getKey());
                for (var x : e.getValue()) {
                    var name = x.name();
                    if (name.indexOf('\t') >= 0 || name.indexOf('\n') >= 0) continue;
                    out.append('\t').append(x.dir() ? (x.hidden() ? 'H' : 'D') : (x.hidden() ? 'G' : 'F')).append(name);
                }
                out.append('\n');
            }
            var tmp = file().resolveSibling("dirs.tsv.part");
            Files.writeString(tmp, out, StandardCharsets.UTF_8);
            Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) { /* the cache is an extra: it is rebuilt */ }
    }

    private DirCache() {}
}
