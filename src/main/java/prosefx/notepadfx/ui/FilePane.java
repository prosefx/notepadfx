package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.List;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;

final class FilePane {
    final MainWindow w;
    final NavPanel nav;
    final TreeView<Path> tree = new TreeView<>();
    final TextField filter = Section.filter("Filter files (regex)");
    final ToggleButton repos = toggle("Git", "Only folders that are git repositories");
    final ToggleButton projects = toggle("Proj", "Only proj projects: a folder with a proj.json or a prp folder");
    final ToggleButton editable = toggle("Text", "Only files notepadfx can edit (text, markdown, code, data)");
    final ToggleButton open = toggle("Open", "Only files open in this window");
    final ToggleButton recent = toggle("7d", "Only files changed in the last 7 days");
    final ToggleButton folders = toggle("Dirs", "Folders only");
    final FlowPane buttons = new FlowPane(3, 3, repos, projects, editable, open, recent, folders);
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
        for (var b : List.of(repos, projects, editable, open, recent, folders)) b.selectedProperty().subscribe(x -> reload());
        buttons.setPadding(new javafx.geometry.Insets(2, 0, 2, 0));
        node = Section.pane(Section.header("Files"), buttons, filter, tree);
        Section.collapsible(node, "files", w);
        node.getStyleClass().add("np-p-files");
    }

    static ToggleButton toggle(String text, String tip) {
        var b = new ToggleButton(text);
        b.getStyleClass().add("np-filter-toggle");
        b.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        b.setTooltip(new Tooltip(tip));
        b.setFocusTraversable(false);
        return b;
    }

    FileFilter buttonsNow() {
        return new FileFilter(repos.isSelected(), projects.isSelected(), editable.isSelected(), open.isSelected(), recent.isSelected(), folders.isSelected());
    }

    private Path wanted;

    /** Selects this file in the tree, opening the folders on the way. A folder still being read (a shared drive) is taken up again when its listing arrives. */
    void reveal(Path p) {
        wanted = p.toAbsolutePath().normalize();
        if (tree.getRoot() == null || root == null || !wanted.startsWith(Path.of(root).toAbsolutePath().normalize())) return;
        var item = tree.getRoot();
        while (!item.getValue().toAbsolutePath().normalize().equals(wanted)) {
            item.setExpanded(true);
            var next = item.getChildren().stream().filter(c -> wanted.startsWith(c.getValue().toAbsolutePath().normalize())).findFirst().orElse(null);
            if (next == null) { whenRead(item); return; }
            item = next;
        }
        tree.getSelectionModel().select(item);
        tree.scrollTo(Math.max(0, tree.getRow(item) - 3));
    }

    private void whenRead(TreeItem<Path> item) {
        if (!Slow.is(item.getValue())) return;
        var target = wanted;
        item.getChildren().addListener(new javafx.collections.ListChangeListener<TreeItem<Path>>() {
            @Override public void onChanged(Change<? extends TreeItem<Path>> c) {
                item.getChildren().removeListener(this);
                Platform.runLater(() -> { if (target.equals(wanted)) reveal(target); });
            }
        });
    }

    /** After the tree was built anew: back to the file on screen. */
    private void revealActive() { if (w.active.get() != null) reveal(w.active.get().path); }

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

    void reload() {
        var gen = ++generation;
        if (root == null) { tree.setRoot(null); return; }
        var dir = Path.of(root);
        var f = buttonsNow();
        var regex = !filter.getText().isBlank();
        var match = Filter.of(filter).test();
        var openNow = new java.util.HashSet<Path>();
        nav.openFiles().forEach(p -> openNow.add(p.toAbsolutePath().normalize()));
        if (!f.any() && !regex) { tree.setRoot(new FileTreeItem(dir)); tree.getRoot().setExpanded(true); revealActive(); return; }
        Thread.ofVirtual().start(() -> {
            var found = FilteredFiles.build(dir, f, match, regex, openNow);
            Platform.runLater(() -> { if (gen == generation) { tree.setRoot(found); revealActive(); } });
        });
    }
}
