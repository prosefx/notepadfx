package prosefx.notepadfx.ui;

import java.nio.file.*;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;

final class ProjectPane {
    final MainWindow w;
    final NavPanel nav;
    final ListView<Path> list = new ListView<>();
    final TextField filter = Section.filter("Filter projects (regex)");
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
        node = Section.pane(Section.header("Organization/Projects"), filter, list);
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
            var shown = WorkspaceCatalog.projects(ws, nav.openFiles(), NavPanel.fxtermTemp()).stream().filter(p -> match.test(p.label())).toList();
            shown.forEach(p -> info.put(p.dir(), p));
            list.getItems().setAll(shown.stream().map(WorkspaceCatalog.Proj::dir).toList());
            select(w.state.project());
        } finally {
            quiet = false;
        }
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
