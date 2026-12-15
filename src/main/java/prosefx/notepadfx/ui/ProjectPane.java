package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.List;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;

final class ProjectPane {
    final MainWindow w;
    final NavPanel nav;
    final ListView<Path> list = new ListView<>();
    final TextField filter = Section.filter("Filter projects (regex)");
    final ToggleButton openOnly, repos, projects;
    final VBox node;
    boolean quiet;
    final java.util.Map<Path, WorkspaceCatalog.Proj> info = new java.util.HashMap<>();

    ProjectPane(MainWindow w, NavPanel nav) {
        this.w = w;
        this.nav = nav;
        list.getStyleClass().add("np-list");
        list.setCellFactory(v -> new ProjectCell(this));
        list.getSelectionModel().selectedItemProperty().subscribe(p -> { if (p != null && !quiet) { nav.projectChosen(p.toString()); w.tabs.reveal(p); } });
        list.setContextMenu(FileMenu.forList(w, list, this::reload));
        filter.textProperty().subscribe(t -> filterChanged());
        filter.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.DOWN) { list.requestFocus(); list.getSelectionModel().selectFirst(); } });
        openOnly = Section.kept(w, "prj-open", "Open", "Only folders that have files open in this window", this::reload);
        repos = Section.kept(w, "prj-git", "Git", "Only git repositories", this::reload);
        projects = Section.kept(w, "prj-proj", "Proj", "Only proj projects: a folder with a proj.json or a prp folder", this::reload);
        var buttons = new javafx.scene.layout.FlowPane(3, 3, openOnly, repos, projects);
        buttons.setPadding(new javafx.geometry.Insets(2, 0, 2, 0));
        node = Section.pane(Section.header("Organization/Projects"), buttons, filter, list);
        Section.collapsible(node, "projects", w);
        node.getStyleClass().add("np-p-prj");
    }

    void filterChanged() {
        var ws = Workspaces.of(w.state.workspace());
        if (ws != null) ws.projectFilter(filter.getText());
        reload();
    }

    void reload() {
        var ws = nav.current();
        var saved = Workspaces.of(w.state.workspace());
        quiet = true;
        try {
            info.clear();
            if (ws == null) { list.getItems().clear(); return; }
            if (saved != null && !filter.getText().equals(saved.projectFilter())) filter.setText(saved.projectFilter());
            var match = matcher(filter.getText());
            Filter.of(filter);
            if (repos.isSelected() || projects.isSelected()) mark(ws);
            var all = ws.slow() ? slowProjects(ws) : WorkspaceCatalog.projects(ws, nav.openFiles(), NavPanel.fxtermTemp());
            var shown = all.stream().filter(p -> match.test(p.label()) && (!openOnly.isSelected() || p.open() > 0) && marked(p.dir())).toList();
            shown.forEach(p -> info.put(p.dir(), p));
            list.getItems().setAll(shown.stream().map(WorkspaceCatalog.Proj::dir).toList());
            select(w.state.project());
        } finally {
            quiet = false;
        }
    }

    record Marks(boolean repo, boolean project) {}

    /** What each folder is, looked up off the UI thread (on a shared drive every folder costs a round trip) and kept until F5. */
    final java.util.Map<Path, Marks> marks = new java.util.concurrent.ConcurrentHashMap<>();
    final java.util.Set<Path> marking = java.util.concurrent.ConcurrentHashMap.newKeySet();

    boolean marked(Path dir) {
        if (!repos.isSelected() && !projects.isSelected()) return true;
        var m = marks.get(dir);
        return m != null && (!repos.isSelected() || m.repo()) && (!projects.isSelected() || m.project());
    }

    void mark(WorkspaceCatalog.Ws ws) {
        var open = List.copyOf(nav.openFiles());
        if (!marking.add(ws.dir())) return;
        Thread.ofVirtual().start(() -> {
            try {
                var missing = WorkspaceCatalog.projects(ws, open, NavPanel.fxtermTemp()).stream().map(WorkspaceCatalog.Proj::dir).filter(p -> !marks.containsKey(p)).toList();
                if (missing.isEmpty()) return;
                missing.parallelStream().forEach(p -> marks.put(p, new Marks(FileFilter.isRepo(p), FileFilter.isProject(p))));
                javafx.application.Platform.runLater(this::reload);
            } finally { marking.remove(ws.dir()); }
        });
    }

    final java.util.Map<Path, Long> refreshed = new java.util.HashMap<>();

    /** A slow workspace: its projects as last known, at once; the folder is read again in the background (not more than once a minute) and the list redrawn if it changed. */
    List<WorkspaceCatalog.Proj> slowProjects(WorkspaceCatalog.Ws ws) {
        var cached = WorkspaceCatalog.projectsCached(ws, nav.openFiles(), NavPanel.fxtermTemp());
        var now = System.currentTimeMillis();
        var last = refreshed.get(ws.dir());
        if (last == null || now - last > 60_000) {
            refreshed.put(ws.dir(), now);
            Thread.ofVirtual().start(() -> {
                var fresh = Dirs.list(ws.dir());
                if (DirCache.put(ws.dir(), fresh) || cached == null) javafx.application.Platform.runLater(() -> { if (ws.dir().toString().equalsIgnoreCase(w.state.workspace())) reload(); });
            });
        }
        return cached != null ? cached : List.of();
    }

    void select(String path) {
        if (path == null) return;
        list.getItems().stream().filter(p -> p.toString().equalsIgnoreCase(path)).findFirst().ifPresent(p -> {
            list.getSelectionModel().select(p);
            list.scrollTo(p);
            nav.projectChosen(p.toString());
        });
    }

    static java.util.function.Predicate<String> matcher(String regex) { return Filter.of(regex).test(); }
}
