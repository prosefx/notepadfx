package prosefx.notepadfx.ui;

import java.nio.file.Path;
import java.util.*;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/** The workspaces in three bands (coding, office, journals/scratchpads), each with an icon and the number of tabs open in it. */
final class WorkspacePane {
    record Band(String title, WorkspaceCatalog.Kind kind) {}

    final MainWindow w;
    final NavPanel nav;
    final ListView<Object> list = new ListView<>();
    final TextField filter = Section.filter("Filter workspaces (regex)");
    final ToggleButton openOnly;
    final Map<WorkspaceCatalog.Kind, ToggleButton> kinds = new EnumMap<>(WorkspaceCatalog.Kind.class);
    final VBox node;
    boolean quiet;
    /** Kept so that close() can take it off the app-wide list again: it held every closed window, with its documents and editors. */
    final ListChangeListener<Object> onList = c -> reload();

    void dispose() { Workspaces.LIST.removeListener(onList); }

    WorkspacePane(MainWindow w, NavPanel nav) {
        this.w = w;
        this.nav = nav;
        list.getStyleClass().add("np-list");
        list.setCellFactory(l -> new WorkspaceCell());
        list.getSelectionModel().selectedItemProperty().subscribe(this::chosen);
        list.setContextMenu(FileMenu.forWorkspaces(w, this));
        Workspaces.LIST.addListener(onList);
        openOnly = Section.kept(w, "ws-open", "Open", "Only workspaces that have files open in this window", this::reload);
        kinds.put(WorkspaceCatalog.Kind.CODING, Section.kept(w, "ws-coding", "Coding", "Coding workspaces (with others of these three: any of them)", this::reload));
        kinds.put(WorkspaceCatalog.Kind.OFFICE, Section.kept(w, "ws-office", "Office", "Office workspaces", this::reload));
        kinds.put(WorkspaceCatalog.Kind.JOURNAL, Section.kept(w, "ws-journal", "Notes", "Journals and scratchpads", this::reload));
        var buttons = new FlowPane(3, 3, openOnly);
        buttons.getChildren().addAll(kinds.values());
        buttons.setPadding(new javafx.geometry.Insets(2, 0, 2, 0));
        filter.textProperty().subscribe(t -> reload());
        filter.setOnKeyPressed(e -> { if (e.getCode() == javafx.scene.input.KeyCode.DOWN) { list.requestFocus(); list.getSelectionModel().selectFirst(); } });
        node = Section.pane(Section.header("Workspaces", Section.tool("+", "Add a workspace folder", this::add)), buttons, filter, list);
        Section.collapsible(node, "workspaces", w);
        node.getStyleClass().add("np-p-ws");
        reload();
    }

    void add() {
        var dir = Prompts.chooseDir(w, "Add workspace folder");
        if (dir != null) { Workspaces.add(dir); select(dir.toString()); }
    }

    Path selectedDir() {
        return list.getSelectionModel().getSelectedItem() instanceof WorkspaceCatalog.Ws ws ? ws.dir() : null;
    }

    void chosen(Object item) {
        if (!quiet && item instanceof WorkspaceCatalog.Ws ws) nav.workspaceChosen(ws.dir().toString());
    }

    void reload() {
        var rows = new ArrayList<Object>();
        WorkspaceCatalog.Kind last = null;
        var match = Filter.of(filter).test();
        var anyKind = kinds.values().stream().anyMatch(ToggleButton::isSelected);
        for (var ws : nav.catalog()) {
            if (openOnly.isSelected() && ws.open() == 0 || anyKind && !kinds.get(ws.kind()).isSelected() || !match.test(ws.name())) continue;
            if (ws.kind() != last) { rows.add(new Band(ws.kind().band, ws.kind())); last = ws.kind(); }
            rows.add(ws);
        }
        quiet = true;
        try { list.getItems().setAll(rows); selectQuietly(w.state.workspace()); } finally { quiet = false; }
    }

    void select(String path) {
        selectQuietly(path);
        nav.workspaceChosen(path);
    }

    void selectQuietly(String path) {
        if (path == null) return;
        var was = quiet;
        quiet = true;
        try {
            for (var i = 0; i < list.getItems().size(); i++) {
                if (list.getItems().get(i) instanceof WorkspaceCatalog.Ws ws && ws.dir().toString().equalsIgnoreCase(path)) { list.getSelectionModel().select(i); list.scrollTo(i); break; }
            }
        } finally { quiet = was; }
    }

    /** One line: a band title, or a workspace with its icon (a coloured letter until it has one), its name and its open count. */
    static final class WorkspaceCell extends ListCell<Object> {
        @Override
        protected void updateItem(Object row, boolean empty) {
            super.updateItem(row, empty);
            setText(null);
            setGraphic(null);
            setTooltip(null);
            setStyle(null);
            if (empty || row == null) return;
            if (row instanceof Band b) {
                var l = new Label(b.title().toUpperCase());
                l.setStyle("-fx-background-color: " + bandColour(b.kind()) + "; -fx-text-fill: white; -fx-font-size: 10.5px; -fx-font-weight: bold; -fx-background-radius: 3; -fx-padding: 2 7 2 7;");
                setGraphic(l);
                setStyle("-fx-padding: 8 4 3 2;");
                return;
            }
            var ws = (WorkspaceCatalog.Ws) row;
            var img = IconLibrary.forWorkspace(ws, 16);
            javafx.scene.Node tile;
            if (img != null) tile = new javafx.scene.image.ImageView(img);
            else {
                var letter = new Label(ws.name().substring(0, 1).toUpperCase());
                letter.setMinSize(16, 16);
                letter.setAlignment(Pos.CENTER);
                letter.setStyle("-fx-background-color: " + colour(ws) + "; -fx-text-fill: white; -fx-font-size: 10px; -fx-font-weight: bold; -fx-background-radius: 4;");
                tile = letter;
            }
            var name = new Label(ws.name());
            var spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            var box = new HBox(6, tile, name, spacer);
            if (ws.open() > 0) {
                var n = new Label(String.valueOf(ws.open()));
                n.getStyleClass().add("np-dirty");
                name.setStyle("-fx-font-weight: bold;");
                box.getChildren().add(n);
            }
            box.setAlignment(Pos.CENTER_LEFT);
            setGraphic(box);
            setTooltip(new Tooltip(ws.dir().toString()));
        }

        /** The bands of the design sketch: slate for coding, brown for office, blue for journals. */
        static String bandColour(WorkspaceCatalog.Kind k) {
            return switch (k) { case CODING -> "#556677"; case OFFICE -> "#8a5a2b"; case JOURNAL -> "#4a6a8a"; };
        }

        static String colour(WorkspaceCatalog.Ws ws) {
            var palette = new String[]{"#2b8a5a", "#c0622b", "#3b6fd6", "#9a4fc4", "#c2487a", "#1f8a9a", "#8a7a1f", "#5a6bd6"};
            return palette[Math.floorMod(ws.name().hashCode(), palette.length)];
        }
    }
}
