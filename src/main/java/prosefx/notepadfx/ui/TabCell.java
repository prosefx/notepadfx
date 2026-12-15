package prosefx.notepadfx.ui;

import prosefx.notepadfx.doc.*;
import java.util.*;
import javafx.animation.*;
import javafx.beans.value.*;
import javafx.css.PseudoClass;
import javafx.scene.control.*;
import javafx.scene.effect.*;
import javafx.scene.input.*;
import javafx.scene.paint.Color;
import javafx.util.Duration;

/** One line of the tab list: a project's header, an open file, or a PRP that is not open. Files and headers can be dragged; headers fold on a click. */
final class TabCell extends ListCell<TabRow> {
    static final PseudoClass ACTIVE = PseudoClass.getPseudoClass("active");
    final TabStrip strip;
    final ChangeListener<Doc> onActive = (o, was, now) -> showActive(true);

    TabCell(TabStrip strip) {
        this.strip = strip;
        setPrefWidth(0);
        setOnDragDetected(this::dragStart);
        setOnDragOver(this::dragOver);
        setOnDragExited(e -> strip.mark(null, false));
        setOnDragDropped(this::dropped);
        setOnDragDone(this::dragDone);
        setOnMouseClicked(this::clicked);
        strip.w.active.addListener(new WeakChangeListener<>(onActive));
        setOnContextMenuRequested(e -> {
            var menu = switch (getItem()) {
                case TabRow.Tab t -> Docs.find(t.path()).map(d -> TabMenu.of(strip.w, d)).orElse(null);
                case TabRow.Header h -> GroupMenu.of(strip, h);
                case TabRow.Ghost g -> GroupMenu.ghost(strip, g);
                case null, default -> null;
            };
            if (menu != null) { menu.show(this, e.getScreenX(), e.getScreenY()); e.consume(); }
        });
    }

    /** The file on screen keeps a glow in the list, wherever the selection is, and flashes brighter for a moment when it becomes the one on screen. */
    void showActive(boolean changed) {
        var a = strip.w.active.get();
        var on = a != null && getItem() instanceof TabRow.Tab t && t.path().equals(a.path);
        pseudoClassStateChanged(ACTIVE, on);
        if (!on) { setEffect(null); return; }
        var accent = Color.web("light".equals(Windows.theme()) ? "#0d9488" : "#2dd4bf");
        var glow = new DropShadow(BlurType.GAUSSIAN, accent, 8, 0.3, 0, 0);
        setEffect(glow);
        if (changed) new Timeline(
            new KeyFrame(Duration.ZERO, new KeyValue(glow.radiusProperty(), 24), new KeyValue(glow.spreadProperty(), 0.7)),
            new KeyFrame(Duration.millis(700), new KeyValue(glow.radiusProperty(), 8), new KeyValue(glow.spreadProperty(), 0.3))).play();
    }

    void clicked(MouseEvent e) {
        switch (getItem()) {
            case TabRow.Header h when e.getButton() == MouseButton.PRIMARY -> { strip.toggle(h.group()); if (h.project().dir() != null) strip.w.nav.follow(h.project().dir()); }
            case TabRow.Ghost g when e.getButton() == MouseButton.PRIMARY -> strip.openGhost(g);
            case TabRow.Tab t when e.getButton() == MouseButton.MIDDLE -> Docs.find(t.path()).ifPresent(this::closeDoc);
            case null, default -> { }
        }
    }

    void closeDoc(Doc d) {
        if (Prompts.confirmClose(strip.w, List.of(d))) strip.remove(d);
    }

    void closeGroup(TabRow.Header h) {
        var docs = strip.docsOf(h.group());
        if (!docs.isEmpty() && Prompts.confirmClose(strip.w, docs)) docs.forEach(strip::remove);
    }

    void dragStart(MouseEvent e) {
        Map<DataFormat, Object> content = switch (getItem()) {
            case TabRow.Tab t -> Map.<DataFormat, Object>of(TabStrip.DOC, t.path().toString());
            case TabRow.Header h when !h.group().isEmpty() -> Map.<DataFormat, Object>of(TabStrip.GROUP, h.group());
            case null, default -> null;
        };
        if (content == null) return;
        var db = startDragAndDrop(TransferMode.MOVE);
        db.setContent(content);
        db.setDragView(snapshot(null, null));
        e.consume();
    }

    void dragOver(DragEvent e) {
        var db = e.getDragboard();
        if (db.hasContent(TabStrip.DOC)) e.acceptTransferModes(TransferMode.MOVE);
        else if (db.hasContent(TabStrip.GROUP) && strip.filter.getText().isBlank() && getItem() != null) {
            e.acceptTransferModes(TransferMode.MOVE);
            strip.mark(getItem().group(), !(getItem() instanceof TabRow.Header));
        }
        e.consume();
    }

    void dropped(DragEvent e) {
        var group = getItem() == null ? null : getItem().group();
        var after = getItem() != null && !(getItem() instanceof TabRow.Header);
        strip.mark(null, false);
        if (e.getDragboard().hasContent(TabStrip.GROUP)) strip.dropGroup(e, group, after);
        else strip.dropDoc(e);
        e.consume();
    }

    void dragDone(DragEvent e) {
        strip.mark(null, false);
        if (e.getTransferMode() != null) { e.consume(); return; }
        switch (getItem()) {
            case TabRow.Tab t -> Docs.find(t.path()).ifPresent(d -> Windows.tearOff(d, e.getScreenX(), e.getScreenY()));
            case TabRow.Header h -> Windows.tearOffGroup(strip.docsOf(h.group()), e.getScreenX(), e.getScreenY());
            case null, default -> { }
        }
        e.consume();
    }

    @Override
    protected double computePrefHeight(double width) {
        if (getGraphic() == null) return super.computePrefHeight(width);
        var inner = width < 0 ? -1 : Math.max(20, width - snappedLeftInset() - snappedRightInset());
        return getGraphic().prefHeight(inner) + snappedTopInset() + snappedBottomInset();
    }

    @Override
    protected void updateItem(TabRow row, boolean empty) {
        super.updateItem(row, empty);
        showActive(false);
        setTooltip(null);
        setStyle(null);
        if (empty || row == null) { setGraphic(null); return; }
        var color = strip.colorOf(row.group());
        var last = strip.lastOfGroup(getIndex());
        var mark = strip.mark;
        var line = mark != null && mark.group().equals(row.group());
        var edge = line && !mark.after() && row instanceof TabRow.Header ? "-fx-border-color: #1f6feb; -fx-border-width: 3 0 0 0;"
            : line && mark.after() && last ? "-fx-border-color: #1f6feb; -fx-border-width: 0 0 3 0;" : null;
        switch (row) {
            case TabRow.Header h -> { setGraphic(RowViews.header(strip, h, hoverProperty(), () -> closeGroup(h))); setStyle("-fx-padding: 2 4 0 4;" + (edge == null ? "" : edge)); }
            case TabRow.Ghost g -> {
                setGraphic(RowViews.ghost(g, color));
                setTooltip(new Tooltip("Not open: click to open " + g.file()));
                setStyle(inGroup(color) + (edge == null ? "" : edge));
            }
            case TabRow.Tab t -> {
                var doc = Docs.find(t.path()).orElse(null);
                if (doc == null) { setGraphic(null); return; }
                setGraphic(RowViews.tab(t, doc, color, hoverProperty().or(selectedProperty()), () -> closeDoc(doc)));
                setTooltip(new Tooltip(t.path().toString()));
                setStyle(inGroup(color) + (edge == null ? "" : edge));
            }
        }
    }

    /** The group's line runs down the left of its files; the padding keeps the tick clear of the pane's edge. */
    static String inGroup(String color) {
        return "-fx-padding: 3 6 3 6; -fx-border-color: transparent transparent transparent " + color + "; -fx-border-width: 0 0 0 3; -fx-border-insets: 0 0 0 10;";
    }
}
