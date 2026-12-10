package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

/** What proj knows about the user's folders (its Settings.toml): the code bases are coding workspaces, the folders of its other groups are office ones. Read only. */
record ProjSettings(List<Path> coding, List<Path> office) {
    static final Pattern CODE = Pattern.compile("^codebase\\.\\w+\\s*=\\s*\\[(.*)]\\s*$");
    static final Pattern GROUP = Pattern.compile("^group\\.[^.]+\\.paths\\s*=\\s*\\[(.*)]\\s*$");
    static final Pattern ITEM = Pattern.compile("'([^']*)'|\"([^\"]*)\"");

    static Path file() {
        var set = System.getProperty("notepadfx.projSettings");
        return set != null ? Path.of(set) : Path.of(System.getProperty("user.home"), "littlejlib", "proj", "Settings.toml");
    }

    static ProjSettings read() { return parse(file()); }

    static ProjSettings parse(Path f) {
        var coding = new ArrayList<Path>();
        var office = new ArrayList<Path>();
        try {
            for (var line : Files.readAllLines(f)) {
                var c = CODE.matcher(line.strip());
                var g = GROUP.matcher(line.strip());
                if (c.matches()) items(c.group(1), coding);
                else if (g.matches()) items(g.group(1), office);
            }
        } catch (Exception e) { /* no proj settings: only the folders the person added */ }
        return new ProjSettings(coding, office);
    }

    private static void items(String list, List<Path> into) {
        var m = ITEM.matcher(list);
        while (m.find()) {
            try { into.add(Path.of(m.group(1) != null ? m.group(1) : m.group(2)).toAbsolutePath().normalize()); } catch (Exception e) { /* not a path */ }
        }
    }
}
