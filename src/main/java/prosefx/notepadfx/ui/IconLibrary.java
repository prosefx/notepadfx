package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javafx.scene.image.Image;

/**
 * Icons are proj's business: proj turns the icon of a proj.json or wsinfo.json (a path beside the file, a GitHub name, a Google Drive id or a direct
 * image link) into one small PNG per project, {@code ~/littlejlib/proj/icons/<uuid>.png}, and notepadfx only reads that file. It never fetches
 * anything. The workspaces that have no json of their own (Notepadfx Temp, Fxterm Temp, a Logseq graph) carry a small icon inside the app.
 * Nothing found: the caller draws a coloured letter.
 */
final class IconLibrary {
    private static final Map<String, Image> CACHE = new ConcurrentHashMap<>();

    static Path cacheDir() {
        var set = System.getProperty("notepadfx.projIcons");
        return set != null ? Path.of(set) : Path.of(System.getProperty("user.home"), "littlejlib", "proj", "icons");
    }

    /** The icon of a tab group's project. */
    static Image forProject(ProjectInfo p, int size) {
        if (p.dir() == null) return null;
        if (p.icon() != null) { var f = load(Path.of(p.icon()), size); if (f != null) return f; }
        var own = fromCache(p.uuid(), size);
        return own != null ? own : forDir(p.dir(), size);
    }

    /** An organisation or project folder as the Organization/Projects list shows it. */
    static Image forDir(Path dir, int size) {
        var d = dir.toAbsolutePath().normalize();
        var notes = prosefx.notepadfx.sys.Home.dir().resolve("journals").toAbsolutePath().normalize();
        if (d.startsWith(notes)) return builtin("notepadfx-temp", size);
        if (d.startsWith(NavPanel.fxtermTemp())) return builtin("fxterm-temp", size);
        var info = ProjectInfo.at(d);
        if (info == null) return null;
        if (info.icon() != null) { var f = load(Path.of(info.icon()), size); if (f != null) return f; }
        return fromCache(info.uuid(), size);
    }

    static Image forWorkspace(WorkspaceCatalog.Ws ws, int size) {
        if (ws.notes()) return builtin("notepadfx-temp", size);
        if (ws.dir().equals(NavPanel.fxtermTemp())) return builtin("fxterm-temp", size);
        if (ws.iconFile() != null) return load(ws.iconFile(), size);
        var own = fromCache(ws.uuid(), size);
        if (own != null) return own;
        return "logseq".equals(ws.style()) || "obsidian".equals(ws.style()) ? builtin("logseq-journals", size) : null;
    }

    /** A picture file beside the json that names it: a local file, never fetched. */
    static Image load(Path f, int size) {
        try {
            return CACHE.computeIfAbsent(f + "@" + Files.getLastModifiedTime(f).toMillis() + "@" + size, k -> new Image(f.toUri().toString(), size, size, true, true));
        } catch (Exception e) { return null; }
    }

    static Image fromCache(String uuid, int size) {
        if (uuid == null || uuid.isBlank() || !uuid.matches("[A-Za-z0-9_-]+")) return null;
        var f = cacheDir().resolve(uuid + ".png");
        try {
            if (!Files.isRegularFile(f)) return null;
            return CACHE.computeIfAbsent(f + "@" + Files.getLastModifiedTime(f).toMillis() + "@" + size, k -> new Image(f.toUri().toString(), size, size, true, true));
        } catch (Exception e) { return null; }
    }

    static Image builtin(String name, int size) {
        return CACHE.computeIfAbsent("builtin:" + name + "@" + size, k -> {
            var in = IconLibrary.class.getResourceAsStream("/prosefx/notepadfx/icons/" + name + ".png");
            return in == null ? null : new Image(in, size, size, true, true);
        });
    }

    private IconLibrary() {}
}
