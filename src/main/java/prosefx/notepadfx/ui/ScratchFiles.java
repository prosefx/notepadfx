package prosefx.notepadfx.ui;

import prosefx.notepadfx.doc.Doc;
import prosefx.notepadfx.doc.Docs;
import prosefx.notepadfx.sys.Home;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import javafx.stage.FileChooser;

/**
 * Scratch tabs, the Notepad habit: an empty tab numbered 1, 2, 3 that is never named or saved unless the person says so. Each one is a
 * small file in notepadfx's own journal folder (so a crash or a restart loses nothing); saving it means choosing where it really lives.
 */
final class ScratchFiles {
    static final Pattern NAME = Pattern.compile("^scratch___(\\d+)\\.md$");

    /** Notepadfx's own little logseq-style graph: pages/ for scratch pages, journals/ for the days. */
    static Path dir() { return Home.dir().resolve("journals").resolve("pages"); }

    static Path dailyDir() { return Home.dir().resolve("journals").resolve("journals"); }

    static OptionalInt number(Path p) {
        var m = NAME.matcher(p.getFileName().toString());
        var dir = p.toAbsolutePath().normalize().getParent();
        return m.matches() && dir != null && dir.equals(dir().toAbsolutePath().normalize()) ? OptionalInt.of(Integer.parseInt(m.group(1))) : OptionalInt.empty();
    }

    static boolean is(Path p) { return number(p).isPresent(); }

    /** The lowest number not in use: 1, then 2 ... a freed number is used again. */
    static int next(Collection<Integer> used) {
        var n = 1;
        while (used.contains(n)) n++;
        return n;
    }

    static void create(MainWindow w) {
        try {
            Files.createDirectories(dir());
            var used = new HashSet<Integer>();
            try (var files = Files.list(dir())) { files.forEach(f -> number(f).ifPresent(used::add)); }
            var file = dir().resolve("scratch___" + next(used) + ".md");
            Files.createFile(file);
            ProjectInfo.forget();
            Windows.open(file);
        } catch (Exception e) { Prompts.error(w, "Could not make a scratch tab", e); }
    }

    /** Saving a scratch tab finalises it: its text is written, then the person says where the file lives and what it is called, and it leaves the scratch folder. */
    static void finalise(MainWindow w, Doc d) {
        try { d.save(); } catch (Exception e) { Prompts.error(w, "Could not save " + d.name(), e); return; }
        var fc = new FileChooser();
        fc.setTitle("Save scratch " + number(d.path).orElse(0) + " as");
        var start = Prompts.startFolder(w);
        if (start != null && !start.startsWith(Home.dir())) fc.setInitialDirectory(start.toFile());
        fc.setInitialFileName(suggest(d.path));
        var f = fc.showSaveDialog(w.stage);
        if (f == null) return;
        moveTo(w, d, f.toPath());
    }

    /** The move itself: never onto a file that is open in a tab or is another scratch file, where the open copy would later overwrite it. */
    static void moveTo(MainWindow w, Doc d, Path to) {
        if (to.toAbsolutePath().normalize().equals(d.path.toAbsolutePath().normalize())) return;
        if (is(to) || Docs.find(to).isPresent()) { Prompts.error(w, to.getFileName() + " is open or is a scratch file: choose another name", null); return; }
        try {
            Files.move(d.path, to, StandardCopyOption.REPLACE_EXISTING);
            Prompts.lastDir = to.getParent();
            Windows.moved(d.path, to);
            ProjectInfo.forget();
            w.tabs.rebuild();
        } catch (Exception e) { Prompts.error(w, "Could not move the scratch file to " + to, e); }
    }

    /** A file name from the first line of the text: "# Call notes" gives "Call notes.md". */
    static String suggest(Path file) {
        try {
            for (var line : Files.readAllLines(file)) {
                var t = line.replaceFirst("^[#>*\\-\\s]+", "").strip();
                if (!t.isEmpty()) return NewFiles.fileName(t.substring(0, Math.min(t.length(), 50)));
            }
        } catch (Exception e) { /* an unreadable file is named untitled */ }
        return "untitled.md";
    }

    /** The first words of the text, to tell scratch tabs apart: "Call notes with Sam"; empty for an empty file. */
    static String hint(Path file) {
        try {
            var key = file + "@" + Files.getLastModifiedTime(file).toMillis();
            var known = HINTS.get(key);
            if (known != null) return known;
            try (var lines = Files.lines(file)) {
                var h = lines.map(l -> l.replaceFirst("^[#>*\\-\\s]+", "").strip()).filter(l -> !l.isEmpty()).findFirst()
                    .map(l -> l.length() > 40 ? l.substring(0, 40) : l).orElse("");
                if (HINTS.size() > 500) HINTS.clear();
                HINTS.put(key, h);
                return h;
            }
        } catch (Exception e) { return ""; }
    }

    private static final java.util.Map<String, String> HINTS = new java.util.concurrent.ConcurrentHashMap<>();

    static boolean blank(Path p) {
        try { return Files.readString(p).isBlank(); } catch (Exception e) { return false; }
    }

    /** A closed scratch tab with nothing in it is deleted; one with text stays, so no stray tab ever costs text. */
    static void closed(Path p) {
        if (is(p) && blank(p)) try { Files.deleteIfExists(p); ProjectInfo.forget(); } catch (Exception e) { /* it stays */ }
    }

    /** At start: scratch files with nothing in them and not open now are deleted. A file with text is never deleted, however old. Returns how many. */
    static int sweep(Path dir, Set<Path> open, java.time.Instant now) {
        var n = 0;
        if (!Files.isDirectory(dir)) return 0;
        try (var files = Files.list(dir)) {
            for (var f : files.filter(x -> NAME.matcher(x.getFileName().toString()).matches()).toList()) {
                if (open.contains(f.toAbsolutePath().normalize())) continue;
                if (blank(f)) { Files.deleteIfExists(f); n++; }
            }
        } catch (Exception e) { /* what could not be swept stays */ }
        return n;
    }

    private ScratchFiles() {}
}
