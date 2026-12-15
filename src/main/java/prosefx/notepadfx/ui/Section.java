package prosefx.notepadfx.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

final class Section {
    static HBox header(String title, Node... tools) {
        var label = new Label(title.toUpperCase());
        label.getStyleClass().add("np-section-title");
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        var box = new HBox(4, label, spacer);
        box.getChildren().addAll(tools);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().add("np-section-header");
        return box;
    }

    static Button tool(String glyph, String tip, Runnable run) {
        var b = new Button(glyph);
        b.getStyleClass().add("np-tool");
        b.setTooltip(new Tooltip(tip));
        b.setFocusTraversable(false);
        b.setOnAction(e -> run.run());
        return b;
    }

    static TextField filter(String prompt) {
        var f = new TextField();
        f.setPromptText(prompt);
        f.getStyleClass().add("np-filter");
        return f;
    }

    static VBox pane(Node header, Node... rest) {
        var box = new VBox(header);
        box.getChildren().addAll(rest);
        if (rest.length > 0) VBox.setVgrow(rest[rest.length - 1], Priority.ALWAYS);
        box.getStyleClass().add("np-pane");
        return box;
    }

    static final String NORMAL = "np-normal";

    /**
     * Folding: a click on the pane's title, or on the arrow at its end, shrinks the pane to its title and the others take the
     * height; the same again gives it its old height back. What is folded is kept per window under the pane's key.
     */
    static void collapsible(VBox pane, String key, MainWindow w) {
        var header = (HBox) pane.getChildren().getFirst();
        var arrow = tool("\u25BE", "", () -> fold(pane, key, w));
        header.getChildren().add(arrow);
        var title = header.getChildren().getFirst();
        title.setCursor(javafx.scene.Cursor.HAND);
        title.setOnMouseClicked(e -> fold(pane, key, w));
        showFold(pane, w.state.collapsed().contains(key));
    }

    static void fold(VBox pane, String key, MainWindow w) {
        var split = pane.getParent() == null ? null : splitOf(pane);
        if (split != null) split.getProperties().putIfAbsent(NORMAL, split.getDividerPositions());
        var folded = !w.state.collapsed().remove(key);
        if (folded) w.state.collapsed().add(key);
        showFold(pane, folded);
        if (split == null) return;
        var normal = (double[]) split.getProperties().get(NORMAL);
        if (split.getItems().stream().noneMatch(Section::folded)) split.getProperties().remove(NORMAL);
        place(split, normal);
        javafx.application.Platform.runLater(() -> { split.layout(); place(split, normal); }); // again once the new heights are laid out
    }

    /** From the last divider to the first and back: a divider never passes its neighbour, so one pass stops at wherever the neighbour still is. */
    private static void place(SplitPane split, double... at) {
        var n = Math.min(at.length, split.getDividers().size());
        for (var i = n - 1; i >= 0; i--) split.setDividerPosition(i, at[i]);
        for (var i = 0; i < n; i++) split.setDividerPosition(i, at[i]);
    }

    static boolean folded(Node pane) { return pane.getProperties().containsKey("np-folded"); }

    /** The dividers as the person left them, whatever is folded now: what is saved, and what unfolding goes back to. */
    static double[] normalPositions(SplitPane split) {
        return split.getProperties().get(NORMAL) instanceof double[] at ? at : split.getDividerPositions();
    }

    /** Sets the dividers for panes some of which may start folded. */
    static void positions(SplitPane split, double... at) {
        split.setDividerPositions(at);
        if (split.getItems().stream().anyMatch(Section::folded)) split.getProperties().put(NORMAL, at); else split.getProperties().remove(NORMAL);
    }

    private static SplitPane splitOf(Node pane) {
        for (var p = pane.getParent(); p != null; p = p.getParent()) if (p instanceof SplitPane s) return s.getOrientation() == javafx.geometry.Orientation.VERTICAL ? s : null;
        return null;
    }

    private static void showFold(VBox pane, boolean folded) {
        var arrow = (Button) ((HBox) pane.getChildren().getFirst()).getChildren().getLast();
        arrow.setText(folded ? "\u25B8" : "\u25BE");
        arrow.getTooltip().setText(folded ? "Unfold this pane" : "Fold this pane to its title");
        if (folded) pane.getProperties().put("np-folded", true); else pane.getProperties().remove("np-folded");
        pane.getChildren().stream().skip(1).forEach(n -> { n.setVisible(!folded); n.setManaged(!folded); });
        pane.setMinHeight(folded ? Region.USE_PREF_SIZE : Region.USE_COMPUTED_SIZE);
        pane.setMaxHeight(folded ? Region.USE_PREF_SIZE : Region.USE_COMPUTED_SIZE);
    }

    /** A filter button whose state is kept with the window. */
    static ToggleButton kept(MainWindow w, String key, String text, String tip, Runnable changed) {
        var b = FilePane.toggle(text, tip);
        b.setSelected(w.state.paneFilters().contains(key));
        b.selectedProperty().addListener((o, was, on) -> {
            w.state.paneFilters().remove(key);
            if (on) w.state.paneFilters().add(key);
            changed.run();
        });
        return b;
    }

    private Section() {}
}
