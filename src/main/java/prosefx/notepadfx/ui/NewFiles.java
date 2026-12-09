package prosefx.notepadfx.ui;

import prosefx.notepadfx.sys.Home;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javafx.scene.control.*;

/** Making and renaming files from the tab list: in a project, in a PRP, beside a file, and scratch files that have no home of their own. */
final class NewFiles {
    static final String DIGITS = "0123456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    /** The folder every scratch file lives in; its tabs form the "Scratch" group. */
    static Path scratchDir() { return Home.dir().resolve("scratch"); }

    /** The next free slot of a PRP (01, 02 ... 0Z, 10 ...), after the highest one used; ZZ is the session logs and is never counted. */
    static String nextSlot(Collection<String> used) {
        var top = 0;
        for (var s : used) if (s.length() == 2 && !s.equals("ZZ") && !s.equals("00")) top = Math.max(top, DIGITS.indexOf(s.charAt(0)) * 34 + DIGITS.indexOf(s.charAt(1)));
        var n = top + 1;
        return "" + DIGITS.charAt(n / 34) + DIGITS.charAt(n % 34);
    }

    /** A name the person typed, made safe as a file name; no dot means a markdown file. */
    static String fileName(String typed) {
        var n = typed.strip().replaceAll("[\\\\/:*?\"<>|]", "_");
        return n.contains(".") ? n : n + ".md";
    }

    static void inFolder(MainWindow w, Path dir, String initial) {
        var typed = Prompts.ask(w, "New file", "File name (in " + dir.getFileName() + ")", initial);
        if (typed == null || typed.isBlank()) return;
        create(w, dir.resolve(fileName(typed)));
    }

    /** A new file of the PRP that {@code any} belongs to, in the next free slot of its number. */
    static void prpFile(MainWindow w, Path any) {
        var prp = PrpName.of(any).orElse(null);
        if (prp == null) return;
        var dir = any.getParent();
        var used = new HashSet<String>();
        try (var files = Files.list(dir)) { files.forEach(f -> PrpName.of(f).filter(n -> n.number().equals(prp.number())).ifPresent(n -> used.add(n.slot()))); }
        catch (Exception e) { Prompts.error(w, "Could not read " + dir, e); return; }
        var slot = nextSlot(used);
        var typed = Prompts.ask(w, "New file of PRP " + prp.shown(), "Name (it becomes " + prp.number() + slot + "-<name>)", "notes");
        if (typed == null || typed.isBlank()) return;
        create(w, dir.resolve(prp.number() + slot + "-" + fileName(typed.strip().replace(' ', '_'))));
    }

    static void scratch(MainWindow w) {
        var dir = scratchDir();
        var stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss"));
        try { Files.createDirectories(dir); } catch (Exception e) { Prompts.error(w, "Could not make " + dir, e); return; }
        create(w, dir.resolve("scratch-" + stamp + ".md"));
    }

    static void create(MainWindow w, Path p) {
        try {
            Files.createDirectories(p.getParent());
            if (!Files.exists(p)) Files.createFile(p);
            ProjectInfo.forget();
            Windows.open(p);
        } catch (Exception e) { Prompts.error(w, "Could not create " + p.getFileName(), e); }
    }

    static void extension(MainWindow w, Path p) {
        var name = p.getFileName().toString();
        var dot = name.lastIndexOf('.');
        var typed = Prompts.ask(w, "Change extension", "Extension of " + name, dot < 0 ? "" : name.substring(dot + 1));
        if (typed == null || typed.isBlank()) return;
        var ext = typed.strip().replaceFirst("^\\.", "");
        var to = p.resolveSibling((dot < 0 ? name : name.substring(0, dot)) + "." + ext);
        if (Files.exists(to)) { Prompts.error(w, to.getFileName() + " already exists", null); return; }
        try { Files.move(p, to); Windows.moved(p, to); } catch (Exception e) { Prompts.error(w, "Could not rename " + name, e); }
    }

    /** The "+" of the list: a scratch file at once, or a file beside the one being edited. */
    static ContextMenu plusMenu(MainWindow w) {
        var m = new ContextMenu(FileMenu.item("New scratch file", () -> scratch(w)));
        var d = w.active.get();
        if (d != null) m.getItems().add(FileMenu.item("New file next to " + d.name() + "...", () -> inFolder(w, d.path.getParent(), "untitled.md")));
        return m;
    }

    private NewFiles() {}
}
