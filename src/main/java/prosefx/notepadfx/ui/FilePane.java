package prosefx.notepadfx.ui;

import java.nio.file.*;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.VBox;

final class FilePane {
    final MainWindow w;
    final NavPanel nav;
    final TreeView<Path> tree = new TreeView<>();
    final TextField filter = Section.filter("Filter files (regex)");
    final VBox node;
    String root;
    int generation;

    FilePane(MainWindow w, NavPanel nav) {
        this.w = w;
        this.nav = nav;
        tree.setShowRoot(false);
        tree.getStyleClass().add("np-tree");
        tree.setCellFactory(t -> new PathCell(false));
        tree.setOnMouseClicked(e -> { if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) openSelected(); });
        tree.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) openSelected(); });
        tree.setContextMenu(FileMenu.forTree(w, tree, this::reload));
        filter.textProperty().subscribe(t -> filterChanged());
        filter.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.DOWN) { tree.requestFocus(); tree.getSelectionModel().selectFirst(); } });
        node = Section.pane(Section.header("Files"), filter, tree);
    }

    void openSelected() {
        var item = tree.getSelectionModel().getSelectedItem();
        if (item != null && Files.isRegularFile(item.getValue())) Windows.open(item.getValue());
    }

    void show(String project) {
        root = project;
        var ws = Workspaces.of(w.state.workspace());
        var saved = ws == null || project == null ? "" : ws.fileFilters().getOrDefault(project, "");
        if (!filter.getText().equals(saved)) filter.setText(saved);
        else reload();
    }

    void filterChanged() {
        var ws = Workspaces.of(w.state.workspace());
        if (ws != null && root != null) ws.fileFilters().put(root, filter.getText());
        reload();
    }

    /** In a coding workspace a project is an organisation and its repositories appear here, the ones with something open; anywhere else the folder's own tree. */
    TreeItem<Path> rootOf(Path dir) {
        var ws = nav.current();
        if (ws == null || ws.kind() != WorkspaceCatalog.Kind.CODING) return new FileTreeItem(dir);
        var repos = new java.util.TreeSet<Path>();
        var direct = false;
        for (var f : nav.openFiles()) {
            var p = f.toAbsolutePath().normalize();
            if (!p.startsWith(dir) || p.equals(dir)) continue;
            var rel = dir.relativize(p);
            if (rel.getNameCount() < 2) { direct = true; continue; }
            repos.add(dir.resolve(rel.getName(0)));
        }
        if (repos.isEmpty() || direct) return new FileTreeItem(dir);
        var top = new TreeItem<>(dir);
        for (var r : repos) { var item = new FileTreeItem(r); item.setExpanded(true); top.getChildren().add(item); }
        return top;
    }

    void reload() {
        var gen = ++generation;
        if (root == null) { tree.setRoot(null); return; }
        var dir = Path.of(root);
        var regex = filter.getText();
        if (regex.isBlank()) { tree.setRoot(rootOf(dir)); tree.getRoot().setExpanded(true); return; }
        var match = Filter.of(filter).test();
        Thread.ofVirtual().start(() -> {
            var found = FileTreeItem.filtered(dir, match);
            Platform.runLater(() -> { if (gen == generation) tree.setRoot(found); });
        });
    }
}
