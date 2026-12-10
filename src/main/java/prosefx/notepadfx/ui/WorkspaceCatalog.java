package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.*;

/**
 * The workspaces the left panes list, worked out from what is known (proj's code bases and office folders, the folders the person added)
 * and from what is open now. Three bands: coding, office, and journals/scratchpads (Fxterm Temp, Notepadfx Temp, logseq graphs).
 */
final class WorkspaceCatalog {
    enum Kind {
        CODING("Coding Workspaces"), OFFICE("Office Workspaces"), JOURNAL("Journals/Scratchpads");
        final String band;
        Kind(String band) { this.band = band; }
    }

    record Ws(Path dir, String name, Kind kind, String uuid, String style, int open, boolean notes, Path iconFile, boolean slow) {}

    /** A project of a workspace, as the list shows it. */
    record Proj(Path dir, String label, int open) {}

    /** {@code home}: the person's own folder, a workspace of its own (coding unless its wsinfo.json says otherwise); null in tests. */
    record Inputs(List<Path> added, List<Path> coding, List<Path> office, List<Path> open, Path fxterm, Path notes, Path home) {}

    static List<Ws> of(Inputs in) {
        var known = new LinkedHashMap<Path, Kind>();
        in.coding().forEach(p -> known.put(p, Kind.CODING));
        in.office().forEach(p -> known.putIfAbsent(p, Kind.OFFICE));
        for (var p : in.added()) known.putIfAbsent(p, kindOf(p));
        if (in.home() != null) known.putIfAbsent(in.home(), Kind.CODING);
        known.put(in.notes(), Kind.JOURNAL);
        var shown = new LinkedHashMap<Path, Kind>();
        known.forEach((p, k) -> { if (p.equals(in.notes()) || Slow.looksSlow(p.toString()) || Files.isDirectory(p)) shown.put(p, k); });
        var counts = new HashMap<Path, Integer>();
        var graphs = new HashMap<Path, Boolean>();
        for (var f : in.open()) {
            var base = specific(f, in, shown, graphs);
            if (base == null) base = baseOf(f, shown.keySet());
            if (base == null) base = implicit(f, in, shown);
            if (base != null) counts.merge(base, 1, Integer::sum);
        }
        var out = new ArrayList<Ws>();
        shown.forEach((dir, kind) -> out.add(describe(dir, kind, counts.getOrDefault(dir, 0), dir.equals(in.notes()), dir.equals(in.fxterm()))));
        out.sort(Comparator.comparing((Ws w) -> w.kind().ordinal()).thenComparing(w -> w.name().toLowerCase()));
        return out;
    }

    private static Ws describe(Path dir, Kind kind, int open, boolean notes, boolean fxterm) {
        var info = WsInfo.read(dir).orElse(null);
        var name = notes ? "Notepadfx Temp" : fxterm ? "Fxterm Temp" : dir.getFileName() == null ? dir.toString() : dir.getFileName().toString();
        var k = kind;
        if (info != null) {
            if (info.name() != null) name = info.name();
            if (info.kind() != null) k = switch (info.kind()) { case "coding" -> Kind.CODING; case "office" -> Kind.OFFICE; case "journal" -> Kind.JOURNAL; default -> kind; };
        }
        var style = info != null ? info.style() : Files.isRegularFile(dir.resolve("logseq").resolve("config.edn")) ? "logseq" : null;
        var icon = info == null || info.iconRel() == null ? null : dir.resolve(info.iconRel()).normalize();
        return new Ws(dir, name, k, info == null ? null : info.uuid(), style, open, notes, icon != null && Files.isRegularFile(icon) ? icon : null,
            info != null && info.slow() || Slow.looksSlow(dir.toString()));
    }

    /** The workspaces that live inside others win: Notepadfx Temp, the Claude temp folder and a Logseq graph, wherever they sit (under the home folder or under code). */
    private static Path specific(Path file, Inputs in, Map<Path, Kind> shown, Map<Path, Boolean> graphs) {
        var f = file.toAbsolutePath().normalize();
        if (f.startsWith(in.notes())) return in.notes();
        if (in.fxterm() != null && f.startsWith(in.fxterm())) { shown.put(in.fxterm(), Kind.JOURNAL); return in.fxterm(); }
        for (var d = f.getParent(); d != null; d = d.getParent()) {
            if (graphs.computeIfAbsent(d, x -> Files.isRegularFile(x.resolve("logseq").resolve("config.edn")))) { shown.put(d, Kind.JOURNAL); return d; }
        }
        return null;
    }

    /** The longest known folder that holds the file. */
    static Path baseOf(Path file, Collection<Path> bases) {
        var f = file.toAbsolutePath().normalize();
        Path best = null;
        for (var b : bases) if (f.startsWith(b) && (best == null || b.getNameCount() > best.getNameCount())) best = b;
        return best;
    }

    /** A workspace nobody listed, found because a file under it is open: the Claude temp folder, a logseq graph, or the folder that holds the file's project. */
    private static Path implicit(Path file, Inputs in, Map<Path, Kind> shown) {
        var f = file.toAbsolutePath().normalize();
        if (in.fxterm() != null && f.startsWith(in.fxterm())) { shown.put(in.fxterm(), Kind.JOURNAL); return in.fxterm(); }
        for (var d = f.getParent(); d != null; d = d.getParent()) {
            if (Files.isRegularFile(d.resolve("logseq").resolve("config.edn"))) { shown.put(d, Kind.JOURNAL); return d; }
        }
        var project = ProjectInfo.of(f).dir();
        var base = project == null ? f.getParent() : project.getParent();
        if (base == null || base.getParent() == null) return null;
        shown.put(base, kindOf(project == null ? base : project));
        return base;
    }

    /** With no wsinfo.json and no listing: a folder that is a git repository or a Maven project (or has one just below it) is coding, any other is office. */
    static Kind kindOf(Path dir) {
        var info = WsInfo.read(dir).map(WsInfo::kind).orElse(null);
        if (info != null) return switch (info) { case "coding" -> Kind.CODING; case "journal" -> Kind.JOURNAL; default -> Kind.OFFICE; };
        if (Files.exists(dir.resolve(".git")) || Files.exists(dir.resolve("pom.xml"))) return Kind.CODING;
        try (var s = Files.list(dir)) { if (s.anyMatch(p -> Files.exists(p.resolve(".git")) || Files.exists(p.resolve("pom.xml")))) return Kind.CODING; }
        catch (Exception e) { /* unreadable: office */ }
        return Kind.OFFICE;
    }

    /** The projects of a workspace: its first-level folders, alphabetical, with what is open in each; the journal workspaces name theirs (Daily, Scratch, Pages, session ...). */
    static List<Proj> projects(Ws ws, List<Path> open, Path fxterm) { return fromEntries(ws, Dirs.list(ws.dir()), open, fxterm); }

    /** The same from what was known last time (null when nothing is): for a slow folder, drawn before it is read. */
    static List<Proj> projectsCached(Ws ws, List<Path> open, Path fxterm) {
        var known = DirCache.get(ws.dir());
        return known == null ? null : fromEntries(ws, known, open, fxterm);
    }

    static List<Proj> fromEntries(Ws ws, List<Dirs.Entry> entries, List<Path> open, Path fxterm) {
        var out = new ArrayList<Proj>();
        for (var e : entries) {
            if (!e.dir() || e.hidden() || e.name().equals("logseq") || FileTreeItem.SKIP.contains(e.name())) continue;
            out.add(new Proj(e.path(), label(ws, e.path(), fxterm), count(e.path(), open)));
        }
        out.sort(Comparator.comparing((Proj p) -> p.label().toLowerCase()));
        return out;
    }

    static String label(Ws ws, Path dir, Path fxterm) {
        var n = dir.getFileName().toString();
        if (ws.notes()) return n.equals("journals") ? "Daily" : n.equals("pages") ? "Scratch" : n;
        if ("logseq".equals(ws.style())) return n.equals("journals") ? "Daily" : n.equals("pages") ? "Pages" : n;
        if (fxterm != null && ws.dir().equals(fxterm)) return "session " + n.substring(0, Math.min(6, n.length()));
        return n;
    }

    static int count(Path dir, List<Path> open) {
        var d = dir.toAbsolutePath().normalize();
        return (int) open.stream().filter(f -> f.toAbsolutePath().normalize().startsWith(d)).count();
    }

    private WorkspaceCatalog() {}
}
