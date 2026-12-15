package prosefx.notepadfx.ui;

import prosefx.notepadfx.doc.*;
import prosefx.notepadfx.state.WindowState;
import java.nio.file.*;
import java.util.*;
import prosefx.notepadfx.sys.*;
import javafx.application.Platform;
import javafx.beans.property.*;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.InputEvent;
import javafx.scene.layout.*;
import javafx.stage.*;

public final class MainWindow {
    final Stage stage = new Stage();
    final WindowState state;
    final ObjectProperty<Doc> active = new SimpleObjectProperty<>();
    final TabStrip tabs;
    final NavPanel nav;
    final TocPane toc;
    final EditorArea area;
    StatusBar status;
    final SplitPane split = new SplitPane();
    /** The open files and, when the setting says so, the outline under them. */
    final SplitPane tabsColumn = new SplitPane();
    final BorderPane root = new BorderPane();

    MainWindow(WindowState state) {
        this.state = state;
        tabs = new TabStrip(this);
        nav = new NavPanel(this);
        toc = new TocPane(this);
        area = new EditorArea(this);
        root.getStyleClass().addAll("np-root", "np-window");
        root.setLeft(Ribbon.build(this));
        root.setCenter(split);
        status = new StatusBar(this);
        root.setBottom(status.node);
        SplitPane.setResizableWithParent(nav.node, false);
        SplitPane.setResizableWithParent(tabs.node, false);
        SplitPane.setResizableWithParent(toc.node, false);
        SplitPane.setResizableWithParent(tabsColumn, false);
        tabsColumn.setOrientation(javafx.geometry.Orientation.VERTICAL);
        layoutPanes();
        var scene = new Scene(root, state.width(), state.height());
        scene.getStylesheets().add(Theme.css());
        Keys.install(scene, this);
        Drop.install(root);
        scene.addEventFilter(InputEvent.ANY, e -> IdleTrim.touch());
        stage.setScene(scene);
        showColour();
        applyTheme();
        stage.setTitle(labelled("notepadfx"));
        stage.focusedProperty().subscribe(f -> { if (f) { Windows.focused = this; DiskWatch.checkAll(); } });
        stage.setOnCloseRequest(e -> { if (!Prompts.confirmClose(this, tabs.docs())) e.consume(); else close(); });
        active.subscribe(this::activate);
        restoreGeometry();
        var restored = new ArrayList<Doc>();
        for (var f : state.files()) if (Slow.is(Path.of(f)) || Files.isRegularFile(Path.of(f))) restored.add(Docs.of(Path.of(f)));
        tabs.insertAll(restored);
        nav.restore();
        Timing.mark("window built");
    }

    /** The window's own name goes first: the taskbar shows only the first letters of a title. */
    String labelled(String title) { var n = state.name(); return n == null || n.isBlank() ? title : n + " | " + title; }

    void label(String name, String colour) {
        state.name(name.isBlank() ? null : name).colour(colour);
        showColour();
        area.title();
        Windows.persist();
    }

    /** The window's colour: its taskbar icon, a line along the top and one beside the ribbon. */
    void showColour() {
        Icons.apply(stage, state.colour());
        root.setStyle(state.colour() == null || state.colour().isBlank() ? null : "-np-window: " + state.colour() + ";");
    }

    void show() {
        stage.show();
        Timing.mark("shown");
        Platform.runLater(this::restoreActive);
    }

    void restoreActive() {
        if (active.get() != null) return;
        var restored = state.activeFile() == null ? null : Docs.find(Path.of(state.activeFile())).filter(tabs::contains).orElse(null);
        if (restored == null && !tabs.isEmpty()) restored = tabs.docs().getFirst();
        if (restored != null) show(restored);
        Timing.mark("file shown");
    }

    void show(Doc d) {
        if (!tabs.contains(d)) tabs.insert(d, -1);
        tabs.select(d);
        active.set(d);
        stage.toFront();
    }

    void activate(Doc d) { area.show(d); if (d != null) nav.follow(d.path); }

    void layoutPanes() {
        var items = new ArrayList<Node>();
        if (state.navVisible()) items.add(nav.node);
        var below = outlineBelow();
        tabsColumn.getItems().clear();
        if (below) {
            tabsColumn.getItems().add(tabs.node);
            if (state.tocVisible()) { tabsColumn.getItems().add(toc.node); Section.positions(tabsColumn, 0.55); }
            items.add(tabsColumn);
        } else items.add(tabs.node);
        items.add(area.node);
        if (state.tocVisible() && !below) items.add(toc.node);
        split.getItems().setAll(items);
        placeDividers();
        Platform.runLater(this::placeDividers);
    }

    void placeDividers() {
        var w = split.getWidth() > 0 ? split.getWidth() : state.width();
        var x = 0.0;
        var i = 0;
        if (state.navVisible()) split.setDividerPosition(i++, (x += state.navWidth()) / w);
        split.setDividerPosition(i++, (x += state.tabsWidth()) / w);
        if (state.tocVisible() && !outlineBelow()) split.setDividerPosition(i, 1 - state.tocWidth() / w);
    }

    void restoreGeometry() {
        state.width(Math.max(640, state.width())).height(Math.max(420, state.height()));
        stage.setWidth(state.width());
        stage.setHeight(state.height());
        if (state.x() != null && onScreen(state.x(), state.y())) { stage.setX(state.x()); stage.setY(state.y()); }
        stage.setMaximized(Boolean.TRUE.equals(state.maximized()));
    }

    static boolean onScreen(double x, double y) {
        return !Screen.getScreensForRectangle(x + 40, y + 10, 80, 20).isEmpty();
    }

    WindowState snapshot() {
        if (!stage.isIconified() && stage.isShowing()) {
            if (!stage.isMaximized()) state.x(stage.getX()).y(stage.getY()).width(stage.getWidth()).height(stage.getHeight());
            state.maximized(stage.isMaximized());
            if (state.navVisible() && nav.node.getWidth() > 0) state.navWidth(nav.node.getWidth());
            if (state.navVisible() && nav.node.getHeight() > 0) state.navSplit(new ArrayList<>(java.util.Arrays.stream(Section.normalPositions(nav.node)).boxed().toList()));
            if (tabs.node.getWidth() > 0) state.tabsWidth(tabs.node.getWidth());
            if (state.tocVisible() && !outlineBelow() && toc.node.getWidth() > 0) state.tocWidth(toc.node.getWidth());
        }
        state.files(new ArrayList<>(tabs.docs().stream().map(d -> d.path.toString()).toList()));
        state.activeFile(active.get() == null ? null : active.get().path.toString());
        state.groupOrder(new ArrayList<>(tabs.groupOrder)).folded(new ArrayList<>(tabs.folded));
        area.rememberCaret();
        return state;
    }

    void applyTheme() {
        area.reapply();
        root.getStyleClass().removeAll("dark", "light");
        root.getStyleClass().add(Windows.theme());
    }

    void close() {
        snapshot();
        nav.workspaces.dispose(); // off the app-wide workspace list, so this window can be freed
        Windows.closed(this);
        tabs.docs().forEach(Docs::close);
        stage.close();
    }

    void save() { Prompts.save(this, active.get()); }

    /** Shift+F4: while a file is locked no other program can write it, so a session must come through notepadfx and cannot step on what is being typed. */
    void toggleLock() {
        var d = active.get();
        if (d == null) return;
        if (d.locked()) { d.unlock(); status.flash(d.name() + " is unlocked: other programs may write it"); return; }
        try { d.lock("person"); status.flash(d.name() + " is locked: other programs cannot write it, sessions must use the notepadfx commands (Shift+F4 unlocks)"); }
        catch (Exception e) { Prompts.error(this, "Could not lock " + d.name(), e); }
    }

    void closeActive() {
        var d = active.get();
        if (d != null && Prompts.confirmClose(this, List.of(d))) tabs.remove(d);
    }

    void refresh() {
        nav.refresh();
        var d = active.get();
        if (d != null && !d.dirty.get()) reload(d);
    }

    /** Reads d again; a failure leaves it as it is and says why. A file that could not be read before gets its editor once it can. */
    void reload(Doc d) {
        var was = d.unreadable();
        try {
            if (d.conflict()) d.takeDisk(); else d.reload();
            if (was != null && active.get() == d) area.show(d);
        } catch (java.io.IOException e) {
            status.flash("Could not read " + d.name() + " again: " + e.getMessage() + ". What is shown is unchanged.");
        }
    }

    void toggleNav() { state.navVisible(!state.navVisible()); snapshot(); layoutPanes(); }

    static boolean outlineBelow() { return Boolean.TRUE.equals(Windows.session.outlineBelow()); }

    void toggleToc() { state.tocVisible(!state.tocVisible()); snapshot(); layoutPanes(); }

    void tearOffActive() {
        var d = active.get();
        if (d != null) Windows.tearOff(d, stage.getX() + 160, stage.getY() + 60);
    }

    void newFile() { NewFileBox.show(this); }

    void openDialog() { Prompts.openFiles(this).forEach(Windows::open); }

    void recent() { Recent.show(this); }

    void nextPane() { Focus.next(this); }

    void onEditor(java.util.function.Consumer<prosefx.notepadfx.editor.Editor> act) { var d = active.get(); if (d != null) act.accept(d.editor()); }

    void toggleSource() {
        var d = active.get();
        if (d == null || !d.toggleSource()) return;
        Folds.restore(d);
        area.show(d); // the status line and the outline follow the new editor through Doc.editorProperty
    }

    void tabsEmptied() { active.set(null); }
}
