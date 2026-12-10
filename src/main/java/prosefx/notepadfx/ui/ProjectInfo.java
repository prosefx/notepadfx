package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/** The project a file belongs to: the nearest folder above it with a {@code prp/proj.json}, which names the project and gives its icon. */
record ProjectInfo(Path dir, String name, String icon, String uuid) {
    static final ProjectInfo NONE = new ProjectInfo(null, "Other", null, null);
    private static final Map<Path, ProjectInfo> CACHE = new ConcurrentHashMap<>();
    private static final String[] PALETTE = {"#2b8a5a", "#c0622b", "#3b6fd6", "#9a4fc4", "#c2487a", "#1f8a9a", "#8a7a1f", "#5a6bd6"};

    /** The key of its group: the project folder, or empty for a file with no project. */
    String key() { return dir == null ? "" : dir.toString(); }

    String color() { return dir == null ? "#7a7f88" : PALETTE[Math.floorMod((uuid != null ? uuid : name).hashCode(), PALETTE.length)]; }

    /** A file's project: the one whose prp/proj.json is nearest above it; scratch files are "Scratch"; any other file belongs to its own folder, named by the folder. */
    static ProjectInfo of(Path file) {
        var dir = file.toAbsolutePath().normalize().getParent();
        if (dir == null) return NONE;
        var scratch = ScratchFiles.dir().toAbsolutePath().normalize();
        if (dir.equals(scratch)) return new ProjectInfo(scratch, "Scratch", null, "scratch");
        var daily = ScratchFiles.dailyDir().toAbsolutePath().normalize();
        if (dir.equals(daily)) return new ProjectInfo(daily, "Daily", null, "daily");
        var known = CACHE.get(dir);
        if (known != null) return known;
        var found = lookup(dir);
        if (found == null) {
            var home = dir.getFileName() != null && dir.getFileName().toString().equals("prp") && dir.getParent() != null ? dir.getParent() : dir;
            found = home.getFileName() == null ? NONE : new ProjectInfo(home, home.getFileName().toString(), null, null);
        }
        CACHE.put(dir, found);
        return found;
    }

    private static ProjectInfo lookup(Path dir) {
        for (var d = dir; d != null; d = d.getParent()) {
            var found = read(d.resolve("prp").resolve("proj.json"));
            if (found != null) return found;
        }
        return null;
    }

    /** The project whose proj.json sits in exactly this folder, or null. */
    static ProjectInfo at(Path dir) { return read(dir.resolve("prp").resolve("proj.json")); }

    private static ProjectInfo read(Path json) {
        try {
            if (!Files.isRegularFile(json)) return null;
            var text = Files.readString(json);
            var name = field(text, "name");
            return name == null ? null : new ProjectInfo(json.getParent().getParent(), name, localIcon(json, text), field(text, "uuid"));
        } catch (Exception e) { return null; }
    }

    /** The picture of the project when it is a file: the object's relpath (beside the proj.json), or the old string form (beside the project root); null for anything proj fetches. */
    private static String localIcon(Path json, String text) {
        var rel = WsInfo.relpath(text);
        var base = json.getParent();
        if (rel == null) {
            var old = field(text, "icon");
            if (old == null || old.startsWith("http")) return null;
            rel = old;
            base = json.getParent().getParent();
        }
        try {
            var f = base.resolve(rel).normalize();
            return Files.isRegularFile(f) ? f.toString() : null;
        } catch (Exception e) { return null; }
    }

    private static String field(String json, String key) {
        var m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    static void forget() { CACHE.clear(); }
}
