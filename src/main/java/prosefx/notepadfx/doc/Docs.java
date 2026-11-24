package prosefx.notepadfx.doc;

import java.nio.file.Path;
import java.util.*;

public final class Docs {
    static final Map<Path, Doc> OPEN = new LinkedHashMap<>();

    public static Doc of(Path p) {
        return OPEN.computeIfAbsent(p.toAbsolutePath().normalize(), k -> { DiskWatch.watch(k); return new Doc(k); });
    }

    public static List<Doc> all() { return List.copyOf(OPEN.values()); }

    public static Optional<Doc> find(Path p) {
        return Optional.ofNullable(OPEN.get(p.toAbsolutePath().normalize()));
    }

    /**
     * A file or folder was renamed or moved in the app: every open document at or under `from` now lives under `to`.
     * Returns those documents, each already re-pointed, so the windows can redraw them.
     */
    public static List<Doc> moved(Path from, Path to) {
        var a = from.toAbsolutePath().normalize();
        var b = to.toAbsolutePath().normalize();
        var out = new ArrayList<Doc>();
        for (var d : List.copyOf(OPEN.values())) {
            if (!d.path.startsWith(a)) continue;
            OPEN.remove(d.path);
            d.path = b.resolve(a.relativize(d.path).toString()).normalize();
            OPEN.put(d.path, d);
            DiskWatch.watch(d.path);
            out.add(d);
        }
        return out;
    }

    public static void close(Doc d) {
        OPEN.remove(d.path);
        d.unlock();
        if (d.hasEditor()) d.editor().close();
        d.closed.complete(null);
    }

    private Docs() {}
}
