package prosefx.notepadfx.ui;

import prosefx.notepadfx.sys.Home;
import java.nio.file.Path;
import java.util.List;
import javafx.geometry.Orientation;
import javafx.scene.control.SplitPane;

final class NavPanel {
    final MainWindow w;
    final WorkspacePane workspaces;
    final ProjectPane projects;
    final FilePane files;
    final SplitPane node = new SplitPane();
    boolean ready;
    private List<WorkspaceCatalog.Ws> catalog = List.of();
    private List<Path> open = List.of();

    /** The workspaces now: what proj knows, what was added, and what is open in this window. */
    List<WorkspaceCatalog.Ws> catalog() { return catalog; }

    static Path fxtermTemp() { return Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize().resolve("claude").resolve("s"); }

    private String catalogKey = "";

    /** Recomputed only when the open files or the added workspaces changed, or when asked to (F5): it reads folders, and on a Drive that is slow. */
    void refreshCatalog() { refreshCatalog(false); }

    void refreshCatalog(boolean force) {
        var key = w.tabs.paths().hashCode() + ":" + Workspaces.LIST.size();
        if (!force && key.equals(catalogKey) && !catalog.isEmpty()) return;
        catalogKey = key;
        open = w.tabs.paths();
        var proj = ProjSettings.read();
        var added = Workspaces.LIST.stream().map(x -> Path.of(x.path()).toAbsolutePath().normalize()).toList();
        catalog = WorkspaceCatalog.of(new WorkspaceCatalog.Inputs(added, proj.coding(), proj.office(), open, fxtermTemp(), Home.dir().resolve("journals").toAbsolutePath().normalize(), Path.of(System.getProperty("user.home")).toAbsolutePath().normalize()));
        Slow.roots(catalog.stream().filter(WorkspaceCatalog.Ws::slow).map(WorkspaceCatalog.Ws::dir).toList());
    }

    WorkspaceCatalog.Ws current() {
        var p = w.state.workspace();
        return p == null ? null : catalog.stream().filter(x -> x.dir().toString().equalsIgnoreCase(p)).findFirst().orElse(null);
    }

    List<Path> openFiles() { return open; }

    NavPanel(MainWindow w) {
        this.w = w;
        workspaces = new WorkspacePane(w, this);
        projects = new ProjectPane(w, this);
        files = new FilePane(w, this);
        node.setOrientation(Orientation.VERTICAL);
        node.getItems().setAll(workspaces.node, projects.node, files.node);
        var at = w.state.navSplit();
        Section.positions(node, at != null && at.size() == 2 ? new double[]{at.get(0), at.get(1)} : new double[]{0.32, 0.58});
        node.getStyleClass().add("np-nav");
        node.setMinWidth(160);
    }

    void restore() {
        ready = true;
        refreshCatalog();
        workspaces.reload();
        projects.reload();
    }

    void workspaceChosen(String path) {
        if (!ready) return;
        if (path != null && path.equals(w.state.workspace())) return;
        w.state.workspace(path);
        w.state.project(null);
        projects.reload();
        files.show(null);
    }

    void projectChosen(String path) {
        if (!ready) return;
        w.state.project(path);
        files.show(path);
    }

    /** The panes show where this file or folder is: its workspace, its project and, in the files pane, its repository. */
    void follow(Path p) {
        if (!ready || p == null) return;
        refreshCatalog();
        var base = WorkspaceCatalog.baseOf(p, catalog.stream().map(WorkspaceCatalog.Ws::dir).toList());
        if (base == null) return;
        var ws = catalog.stream().filter(x -> x.dir().equals(base)).findFirst().get();
        var proj = WorkspaceCatalog.projects(ws, open, fxtermTemp()).stream().filter(x -> p.toAbsolutePath().normalize().startsWith(x.dir())).findFirst().orElse(null);
        var wsNow = base.toString();
        var projNow = proj == null ? null : proj.dir().toString();
        if (!(wsNow.equals(w.state.workspace()) && java.util.Objects.equals(projNow, w.state.project()))) {
            w.state.workspace(wsNow).project(projNow);
            workspaces.reload();
            projects.reload();
            if (!java.util.Objects.equals(projNow, files.root)) files.show(projNow); // the project may be filtered out of its list
        }
        files.reveal(p);
    }

    void refresh() {
        WsInfo.KNOWN.clear();
        projects.marks.clear();
        refreshCatalog(true);
        workspaces.reload();
        projects.reload();
        files.reload();
    }

    void refreshOpen() {
        if (!ready) return;
        refreshCatalog();
        workspaces.reload();
        projects.reload();
        files.reload();
    }
}
