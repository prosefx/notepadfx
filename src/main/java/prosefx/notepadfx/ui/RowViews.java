package prosefx.notepadfx.ui;

import prosefx.notepadfx.doc.Doc;
import prosefx.notepadfx.sys.Journal;
import java.time.format.*;
import java.nio.file.Path;
import java.util.Locale;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ObservableBooleanValue;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;

/** What each kind of line of the tab list looks like. */
final class RowViews {

    /** A project's header; its count turns into a cross, in the same place, while the pointer is over it. */
    static Node header(TabStrip s, TabRow.Header h, ObservableBooleanValue hover, Runnable close) {
        var arrow = new Label(h.folded() ? "▸" : "▾");
        arrow.setMinWidth(12);
        var name = new Label(h.project().name());
        name.setStyle("-fx-font-weight: bold;");
        name.getStyleClass().add("np-tab-name");
        var count = new Label(String.valueOf(h.count()));
        count.getStyleClass().add("np-dirty");
        count.opacityProperty().bind(Bindings.when(hover).then(0.0).otherwise(1.0));
        var x = new Button("✕");
        x.getStyleClass().add("np-tab-close");
        x.setFocusTraversable(false);
        x.setOnAction(e -> close.run());
        x.opacityProperty().bind(Bindings.when(hover).then(1.0).otherwise(0.0));
        x.mouseTransparentProperty().bind(Bindings.not(hover));
        var slot = new StackPane(count, x);
        slot.setMinWidth(26);
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        var box = new HBox(6, arrow, icon(s, h.project()), name, spacer, slot);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setStyle("-fx-background-color: " + h.project().color() + "33; -fx-background-radius: 4; -fx-padding: 4 6 4 6;");
        return box;
    }

    static Node icon(TabStrip s, ProjectInfo p) {
        var img = IconLibrary.forProject(p, 16);
        if (img != null) return new ImageView(img);
        var tile = new Label(p.dir() == null ? "·" : p.name().substring(0, 1).toUpperCase());
        tile.setMinSize(16, 16);
        tile.setAlignment(Pos.CENTER);
        tile.setStyle("-fx-background-color: " + p.color() + "; -fx-text-fill: white; -fx-font-size: 10px; -fx-font-weight: bold; -fx-background-radius: 4;");
        return tile;
    }

    /** An open file: a tick off the group's line, the number badge (a PRP) and the name wrapped to the pane, a dirty dot and a close button. */
    static Node tab(TabRow.Tab t, Doc d, String color, ObservableBooleanValue showClose, Runnable close) {
        var scratch = ScratchFiles.number(t.path());
        var day = Journal.dayOf(Journal.PATTERN, t.path());
        var badge = scratch.isPresent() ? String.valueOf(scratch.getAsInt())
            : day.isPresent() ? day.get().getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            : t.prp() == null ? null : t.child() ? "·" + (t.prp().slot().equals("..") ? "" : t.prp().slot()) : t.prp().badge();
        var text = scratch.isPresent() ? hintOrScratch(t.path())
            : day.isPresent() ? DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH).format(day.get())
            : t.prp() == null ? d.path.getFileName().toString() : t.prp().title();
        var name = name(text);
        var dot = new Label("●");
        dot.getStyleClass().add("np-dirty");
        dot.opacityProperty().bind(Bindings.when(d.dirty).then(1.0).otherwise(0.0));
        dot.setMinWidth(Region.USE_PREF_SIZE);
        var x = new Button("✕");
        x.opacityProperty().bind(Bindings.when(showClose).then(1.0).otherwise(0.0));
        x.mouseTransparentProperty().bind(Bindings.not(showClose));
        x.setMinWidth(Region.USE_PREF_SIZE);
        x.getStyleClass().add("np-tab-close");
        x.setFocusTraversable(false);
        x.setOnAction(e -> close.run());
        return line(t.child(), color, badge, t.prp() != null && (t.child() || !t.prp().main()), name, dot, x);
    }

    private static String hintOrScratch(Path p) {
        var h = ScratchFiles.hint(p);
        return h.isEmpty() ? "scratch" : h;
    }

    static Node ghost(TabRow.Ghost g, String color) {
        var name = name(g.prp().title());
        name.setStyle("-fx-font-style: italic; -fx-opacity: 0.6;");
        return line(false, color, g.prp().shown(), true, name);
    }

    private static Label name(String text) {
        var name = new Label(text);
        name.getStyleClass().add("np-tab-name");
        name.setWrapText(true);
        name.setMinHeight(Region.USE_PREF_SIZE);
        name.setMinWidth(70);
        name.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(name, Priority.ALWAYS);
        return name;
    }

    private static Node line(boolean child, String color, String badge, boolean outlined, Node name, Node... end) {
        var tick = new Region();
        tick.setMinSize(child ? 8 : 6, 2);
        tick.setMaxHeight(2);
        tick.setStyle("-fx-background-color: " + color + (child ? "99" : "cc") + ";");
        var box = new HBox(6);
        if (child) box.getChildren().add(spacer(12));
        box.getChildren().add(tick);
        if (badge != null) {
            var b = new Label(badge);
            b.setStyle(outlined
                ? "-fx-border-color: " + color + "; -fx-text-fill: " + color + "; -fx-border-radius: 8; -fx-padding: 0 6 0 6; -fx-font-size: 11px;"
                : "-fx-background-color: " + color + "; -fx-text-fill: white; -fx-background-radius: 8; -fx-padding: 0 6 0 6; -fx-font-size: 11px; -fx-font-weight: bold;");
            b.setMinWidth(Region.USE_PREF_SIZE);
            box.getChildren().add(b);
        }
        box.getChildren().add(name);
        box.getChildren().addAll(end);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static Region spacer(double w) {
        var r = new Region();
        r.setMinWidth(w);
        return r;
    }

    private RowViews() {}
}
