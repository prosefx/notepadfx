package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.Optional;
import java.util.regex.Pattern;

/** The optional {@code wsinfo.json} in the root of a workspace folder: its name, icon and kind (coding, office or journal), and for a journal the style (logseq or obsidian). */
record WsInfo(String uuid, String name, String shortName, String iconRel, String kind, String style, boolean slow) {
    static final String FILE = "wsinfo.json";

    static Optional<WsInfo> read(Path dir) {
        try {
            var f = dir.resolve(FILE);
            if (!Files.isRegularFile(f)) return Optional.empty();
            var t = Files.readString(f);
            return Optional.of(new WsInfo(field(t, "uuid"), field(t, "name"), field(t, "shortName"), relpath(t), field(t, "kind"), field(t, "style"), Pattern.compile("\"slow\"\\s*:\\s*true").matcher(t).find()));
        } catch (Exception e) { return Optional.empty(); }
    }

    /** The icon is an object; a path beside the file is the one form read here (proj resolves the others into its cache). */
    static String relpath(String json) {
        var m = Pattern.compile("\"icon\"\\s*:\\s*\\{[^}]*\"relpath\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private static String field(String json, String key) {
        var m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }
}
