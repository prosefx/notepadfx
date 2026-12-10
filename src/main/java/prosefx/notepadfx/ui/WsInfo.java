package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.Optional;
import java.util.regex.Pattern;

/** The optional {@code wsinfo.json} in the root of a workspace folder: its name, icon and kind (coding, office or journal), and for a journal the style (logseq or obsidian). */
record WsInfo(String uuid, String name, String shortName, String icon, String kind, String style) {
    static final String FILE = "wsinfo.json";

    static Optional<WsInfo> read(Path dir) {
        try {
            var f = dir.resolve(FILE);
            if (!Files.isRegularFile(f)) return Optional.empty();
            var t = Files.readString(f);
            return Optional.of(new WsInfo(field(t, "uuid"), field(t, "name"), field(t, "shortName"), field(t, "icon"), field(t, "kind"), field(t, "style")));
        } catch (Exception e) { return Optional.empty(); }
    }

    private static String field(String json, String key) {
        var m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }
}
