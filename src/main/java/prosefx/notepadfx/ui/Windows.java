package prosefx.notepadfx.ui;

import prosefx.notepadfx.doc.*;
import prosefx.notepadfx.state.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;

public final class Windows {
    static final List<MainWindow> ALL = new ArrayList<>();
    static Session session;
    /** `--wait`: a private, throw-away instance for an editor hook. It reads the user's settings, never writes them, and ends when its file is closed. */
    public static boolean standalone;
    static MainWindow focused;

    public static void start(Session s, List<String> args) {
        session = s;
        if (s.layoutVersion() == null) s.layoutVersion(1).outlineBelow(true);
        DiskChanges.install();
        Workspaces.load(s);
        if (s.windows().isEmpty()) newWindow();
        else for (var ws : List.copyOf(s.windows())) open(ws);
        if (!args.isEmpty()) handle(args);
        if (standalone) exitWhenClosed(args);
        else Platform.runLater(() -> ScratchFiles.sweep(ScratchFiles.dir(), Docs.all().stream().map(d -> d.path.toAbsolutePath().normalize()).collect(java.util.stream.Collectors.toSet()), java.time.Instant.now()));
    }

    static void exitWhenClosed(List<String> args) {
        var closed = args.stream().filter(a -> !a.startsWith("-")).map(Path::of).filter(Files::isRegularFile).map(f -> Docs.of(f).closed).toArray(CompletableFuture[]::new);
        CompletableFuture.allOf(closed).thenRun(() -> Platform.runLater(Platform::exit));
    }

    public static void handle(List<String> args) {
        var snap = args.stream().filter(a -> a.startsWith("--snapshot=")).findFirst();
        if (snap.isPresent()) { Snapshots.write(ALL, snap.get().substring(11)); return; }
        var files = args.stream().filter(a -> !a.startsWith("-")).map(Path::of).toList();
        var fresh = files.isEmpty() || args.contains("--new-window") ? newWindow() : null;
        for (var f : files) {
            var was = Docs.find(f).isPresent();
            if (fresh != null && !Files.isDirectory(f)) { remember(f); intoWindow(Docs.of(f), fresh); } else open(f);
            AgentOpen.after(f.toAbsolutePath().normalize(), was, args);
        }
        target().stage.toFront();
    }

    /** A document goes into this window; one already open in another window moves (as a torn-off tab does), so no document is ever in two windows at once. */
    static void intoWindow(Doc d, MainWindow to) {
        var owner = windowOf(d);
        if (owner != null && owner != to) move(d, to, -1); else to.show(d);
    }

    static MainWindow target() { return focused != null && ALL.contains(focused) ? focused : ALL.getLast(); }

    public static MainWindow newWindow() {
        var ws = new WindowState();
        if (!ALL.isEmpty()) ws.workspace(target().state.workspace()).project(target().state.project());
        return open(ws);
    }

    static MainWindow open(WindowState ws) {
        if (ws.colour() == null) ws.colour(WindowLabel.unused(ALL.stream().map(x -> x.state.colour()).toList()));
        var w = new MainWindow(ws);
        ALL.add(w);
        w.show();
        return w;
    }

    public static void open(Path p) {
        if (Files.isDirectory(p)) {
            Workspaces.add(p);
            target().nav.workspaces.select(p.toAbsolutePath().normalize().toString());
            return;
        }
        remember(p);
        var doc = Docs.of(p);
        var owner = windowOf(doc);
        (owner != null ? owner : target()).show(doc);
    }

    static final int RECENT_MAX = 100;

    /** Newest first, one entry per file, kept in session.json. */
    static void remember(Path p) {
        var list = new ArrayList<>(session.recent());
        var s = p.toAbsolutePath().normalize().toString();
        list.remove(s);
        list.addFirst(s);
        session.recent(new ArrayList<>(list.subList(0, Math.min(list.size(), RECENT_MAX))));
    }

    /**
     * A file or folder was renamed or moved in the app. Open documents under it follow it (so the next save goes to the new
     * place and does not bring the old file back), and what the session remembers by path (caret, zoom, folds, recent) moves with them.
     */
    static void moved(Path from, Path to) {
        var docs = Docs.moved(from, to);
        if (docs.isEmpty()) return;
        var a = from.toAbsolutePath().normalize();
        var b = to.toAbsolutePath().normalize();
        for (var m : List.of(session.carets(), session.zooms(), session.folds())) rekey(m, a, b);
        session.recent(new ArrayList<>(session.recent().stream().map(s -> Path.of(s).startsWith(a) ? b.resolve(a.relativize(Path.of(s)).toString()).toString() : s).toList()));
        for (var w : ALL) { ProjectInfo.forget(); w.tabs.parents.clear(); w.tabs.rebuild(); w.area.title(); w.status.refresh(); }
        persist();
    }

    static <V> void rekey(Map<String, V> m, Path a, Path b) {
        for (var k : List.copyOf(m.keySet())) {
            var p = Path.of(k);
            if (p.startsWith(a)) m.put(b.resolve(a.relativize(p).toString()).toString(), m.remove(k));
        }
    }

    static void forget(Path p) {
        var list = new ArrayList<>(session.recent());
        list.remove(p.toAbsolutePath().normalize().toString());
        session.recent(list);
    }

    static MainWindow windowOf(Doc d) {
        return ALL.stream().filter(w -> w.tabs.contains(d)).findFirst().orElse(null);
    }

    static void move(Doc d, MainWindow to, int index) {
        var from = windowOf(d);
        if (from != null) from.tabs.detach(d);
        to.tabs.insert(d, index);
        to.show(d);
        if (from != null && from != to && from.tabs.isEmpty() && ALL.size() > 1) from.close();
    }

    static void tearOff(Doc d, double screenX, double screenY) {
        var from = windowOf(d);
        if (from != null && from.tabs.size() == 1) { from.stage.setX(screenX - 120); from.stage.setY(screenY - 20); return; }
        var ws = new WindowState().x(screenX - 120).y(screenY - 20).width(1000.0).height(720.0);
        if (from != null) ws.workspace(from.state.workspace()).project(from.state.project());
        move(d, open(ws), 0);
    }

    /** A whole project's files go to a new window (or, when they are all the window has, the window moves). */
    static void tearOffGroup(List<Doc> docs, double screenX, double screenY) {
        if (docs.isEmpty()) return;
        var from = windowOf(docs.getFirst());
        if (from != null && from.tabs.size() == docs.size()) { from.stage.setX(screenX - 120); from.stage.setY(screenY - 20); return; }
        tearOff(docs.getFirst(), screenX, screenY);
        var to = windowOf(docs.getFirst());
        for (var d : docs.subList(1, docs.size())) move(d, to, -1);
    }

    static void closed(MainWindow w) {
        if (focused == w) focused = null; // the last focused window must not stay held after it closes
        if (ALL.size() == 1) { persist(); Platform.exit(); return; }
        ALL.remove(w);
        persist();
    }

    public static void persist() {
        if (standalone) return;
        session.windows(new ArrayList<>(ALL.stream().map(MainWindow::snapshot).toList()));
        Workspaces.save(session);
        Store.save(session);
    }

    public static void toggleTheme() {
        session.theme("dark".equals(session.theme()) ? "light" : "dark");
        ALL.forEach(MainWindow::applyTheme);
        persist();
    }

    static String theme() { return session.theme(); }


    private Windows() {}
}
