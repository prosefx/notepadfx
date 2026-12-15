package prosefx.notepadfx.ui;

import prosefx.notepadfx.doc.*;
import java.nio.file.*;
import java.util.*;
import javafx.collections.*;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;

/**
 * The open files of a window as a list grouped by project (see {@link TabRows}). {@code items} stays the truth: the files in the order
 * they were opened, which is what is saved; the list shows them grouped, and the user's own order is that of the groups.
 */
final class TabStrip {
    static final DataFormat DOC = new DataFormat("application/x-notepadfx-doc");
    static final DataFormat GROUP = new DataFormat("application/x-notepadfx-group");

    /** Where a dragged group would land: before the group, or after it. */
    record Mark(String group, boolean after) {}

    final MainWindow w;
    final ObservableList<Doc> items = FXCollections.observableArrayList();
    final ObservableList<TabRow> rows = FXCollections.observableArrayList();
    final ListView<TabRow> list = new ListView<>(rows);
    final TextField filter = Section.filter("Filter (regex)");
    final VBox node;
    final List<String> groupOrder;
    final Set<String> folded;
    final Map<String, ProjectInfo> projects = new HashMap<>();
    final Map<Path, Optional<Path>> parents = new HashMap<>();
    Mark mark;
    private boolean quiet;

    TabStrip(MainWindow w) {
        this.w = w;
        groupOrder = new ArrayList<>(w.state.groupOrder());
        folded = new HashSet<>(w.state.folded());
        list.getStyleClass().add("np-tabs");
        list.setCellFactory(v -> new TabCell(this));
        list.getSelectionModel().selectedItemProperty().subscribe(r -> {
            if (!quiet && r instanceof TabRow.Tab t) Docs.find(t.path()).ifPresent(w.active::set);
        });
        list.setOnKeyPressed(this::key);
        list.setOnDragOver(e -> {
            if (e.getDragboard().hasContent(DOC) || e.getDragboard().hasContent(GROUP) && filter.getText().isBlank()) e.acceptTransferModes(TransferMode.MOVE);
            e.consume();
        });
        list.setOnDragDropped(e -> { if (e.getDragboard().hasContent(GROUP)) dropGroup(e, null, true); else dropDoc(e); e.consume(); });
        list.setPlaceholder(new Label(""));
        items.addListener((ListChangeListener<Doc>) c -> { rebuild(); if (w.nav != null) w.nav.refreshOpen(); });
        filter.textProperty().subscribe(t -> rebuild());
        filter.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ESCAPE) { filter.clear(); list.requestFocus(); e.consume(); } });
        VBox.setVgrow(list, Priority.ALWAYS);
        var plus = Section.tool("+", "New file: scratch, or next to the open one", () -> { });
        plus.setOnAction(e -> NewFiles.plusMenu(w).show(plus, javafx.geometry.Side.BOTTOM, 0, 0));
        node = new VBox(Section.header("Open files", plus), filter, list);
        node.getStyleClass().addAll("np-pane", "np-p-tabs");
        Section.collapsible(node, "open", w);
        node.setMinWidth(170);
    }

    List<Path> paths() { return items.stream().map(d -> d.path).toList(); }

    void rebuild() {
        var f = Filter.of(filter);
        var test = f.test();
        var built = TabRows.build(paths(), groupOrder, folded, p -> test.test(p.toString()), ProjectInfo::of, this::parentOf);
        for (var g : built.groups()) if (!g.isEmpty() && !groupOrder.contains(g)) groupOrder.add(g);
        built.rows().forEach(r -> { if (r instanceof TabRow.Header h) projects.put(h.group(), h.project()); });
        quiet = true;
        try { rows.setAll(built.rows()); selectActive(); } finally { quiet = false; }
    }

    void selectActive() {
        var a = w.active.get();
        if (a == null) return;
        for (var i = 0; i < rows.size(); i++) {
            if (rows.get(i) instanceof TabRow.Tab t && t.path().equals(a.path)) { list.getSelectionModel().select(i); return; }
        }
    }

    /** The file of a PRP that is not open, found beside the open file of it. */
    Optional<Path> parentOf(Path sub) {
        var known = parents.get(sub);
        if (known != null) return known;
        var number = PrpName.of(sub).map(PrpName::number).orElse("");
        try (var files = Files.list(sub.getParent())) {
            var found = files.sorted().filter(x -> PrpName.of(x).filter(n -> n.main() && n.number().equals(number)).isPresent()).findFirst();
            if (found.isPresent()) parents.put(sub, found);
            return found;
        } catch (Exception e) { return Optional.empty(); }
    }

    String colorOf(String group) { return projects.getOrDefault(group, ProjectInfo.NONE).color(); }

    boolean lastOfGroup(int index) {
        return index + 1 >= rows.size() || !rows.get(index + 1).group().equals(rows.get(index).group());
    }

    void mark(String group, boolean after) {
        var m = group == null ? null : new Mark(group, after);
        if (Objects.equals(m, mark)) return;
        mark = m;
        list.refresh();
    }

    /** A project chosen in the panes: its group comes into view and unfolds; nothing is opened. */
    void reveal(Path projectDir) {
        var dir = projectDir.toAbsolutePath().normalize();
        for (var inside : new boolean[]{true, false}) for (var d : items) {
            var p = ProjectInfo.of(d.path);
            if (p.dir() != null && (inside ? p.dir().startsWith(dir) : dir.startsWith(p.dir()))) {
                folded.remove(p.key());
                rebuild();
                for (var i = 0; i < rows.size(); i++) if (rows.get(i) instanceof TabRow.Header h && h.group().equals(p.key())) { list.scrollTo(i); return; }
                return;
            }
        }
    }

    void toggle(String group) {
        if (!folded.remove(group)) folded.add(group);
        rebuild();
    }

    void key(KeyEvent e) {
        var row = list.getSelectionModel().getSelectedItem();
        switch (row) {
            case TabRow.Header h when e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE -> toggle(h.group());
            case TabRow.Header h when e.getCode() == KeyCode.LEFT && !h.folded() -> toggle(h.group());
            case TabRow.Header h when e.getCode() == KeyCode.RIGHT && h.folded() -> toggle(h.group());
            case TabRow.Ghost g when e.getCode() == KeyCode.ENTER -> openGhost(g);
            case null, default -> { return; }
        }
        e.consume();
    }

    void openGhost(TabRow.Ghost g) {
        Windows.intoWindow(Docs.of(g.file()), w);
    }

    List<Doc> docsOf(String group) {
        return items.stream().filter(d -> ProjectInfo.of(d.path).key().equals(group)).toList();
    }

    /** A file dragged here from another window comes over; one dragged inside this window stays where the list puts it. */
    void dropDoc(DragEvent e) {
        var path = (String) e.getDragboard().getContent(DOC);
        var doc = path == null ? null : Docs.find(Path.of(path)).orElse(null);
        if (doc != null && !contains(doc)) Windows.move(doc, w, -1);
        e.setDropCompleted(doc != null);
    }

    /** A group dragged onto the line of {@code target} (null: the end) goes before or after it; one that is in another window comes with its files. */
    void dropGroup(DragEvent e, String target, boolean after) {
        var key = (String) e.getDragboard().getContent(GROUP);
        var ok = key != null && !key.isEmpty() && filter.getText().isBlank();
        if (ok) {
            for (var other : List.copyOf(Windows.ALL)) if (other != w) other.tabs.docsOf(key).forEach(d -> Windows.move(d, w, -1));
            rebuild();
            groupOrder.remove(key);
            var at = target == null || target.isEmpty() ? groupOrder.size() : groupOrder.indexOf(target) + (after ? 1 : 0);
            groupOrder.add(Math.max(0, Math.min(at, groupOrder.size())), key);
            rebuild();
        }
        e.setDropCompleted(ok);
    }

    ObservableList<Doc> docs() { return items; }

    boolean contains(Doc d) { return items.contains(d); }

    boolean isEmpty() { return items.isEmpty(); }

    int size() { return items.size(); }

    void insert(Doc d, int index) {
        if (contains(d)) items.remove(d);
        var i = index < 0 || index > size() ? size() : index;
        items.add(i, d);
    }

    /** Many files at once (the window restoring its tabs): the list and the panes are worked out once, not once per file. */
    void insertAll(java.util.Collection<Doc> docs) {
        items.addAll(docs.stream().filter(d -> !items.contains(d)).toList());
    }

    void select(Doc d) {
        var key = ProjectInfo.of(d.path).key();
        if (folded.remove(key)) rebuild();
        if (!Filter.of(filter).test().test(d.path.toString())) filter.clear();
        quiet = true;
        try {
            for (var i = 0; i < rows.size(); i++) {
                if (rows.get(i) instanceof TabRow.Tab t && t.path().equals(d.path)) { list.getSelectionModel().select(i); list.scrollTo(i); break; }
            }
        } finally { quiet = false; }
    }

    /** The open files in the order the list shows them. */
    List<Doc> shownOrder() {
        return TabRows.order(paths(), groupOrder, ProjectInfo::of).stream().map(p -> Docs.find(p).orElse(null)).filter(Objects::nonNull).toList();
    }

    void detach(Doc d) {
        var order = new ArrayList<>(shownOrder());
        var at = order.indexOf(d);
        items.remove(d);
        order.remove(d);
        if (w.active.get() != d) return;
        if (order.isEmpty()) w.tabsEmptied(); else w.show(order.get(Math.max(0, Math.min(at, order.size() - 1))));
    }

    void remove(Doc d) {
        var path = d.path;
        if (ScratchFiles.is(path) && d.dirty.get()) try { d.save(); } catch (Exception e) { return; }
        detach(d);
        Docs.close(d);
        ScratchFiles.closed(path);
        w.nav.refreshOpen();
    }

    void step(int by) {
        var order = shownOrder();
        if (order.isEmpty()) return;
        var i = Math.max(0, order.indexOf(w.active.get()));
        w.show(order.get(Math.floorMod(i + by, order.size())));
    }

    void focus() { list.requestFocus(); }
}
