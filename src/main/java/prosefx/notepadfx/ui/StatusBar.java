package prosefx.notepadfx.ui;

import prosefx.notepadfx.doc.Doc;
import java.nio.file.Files;
import java.time.*;
import java.time.format.DateTimeFormatter;
import javafx.animation.PauseTransition;
import javafx.beans.value.ChangeListener;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

final class StatusBar {
    static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    final MainWindow w;
    final Label info = new Label(), path = new Label(), updateNotice = new Label(), flash = new Label();
    final PauseTransition flashOff = new PauseTransition(Duration.seconds(10));
    final FlowPane legend = new FlowPane(2, 0);
    final VBox node;
    /** A caret move or a state change redraws the line from what is known; only a change of the text recounts. */
    final PauseTransition debounce = new PauseTransition(Duration.millis(400)), recount = new PauseTransition(Duration.millis(400));
    final ChangeListener<Object> update = (o, a, b) -> debounce.playFromStart();
    final ChangeListener<Object> edited = (o, a, b) -> recount.playFromStart();
    final ChangeListener<Boolean> cleaned = (o, was, dirty) -> { if (!dirty) readFacts(); debounce.playFromStart(); };
    Doc doc;
    int words, chars;
    /** Modified time, size and encoding, read off the UI thread when the file is opened, saved or reloaded (not on every caret move). */
    String facts = "";

    StatusBar(MainWindow w) {
        this.w = w;
        for (var a : Action.values()) {
            var b = new Button(a.keyName() + " " + a.label);
            b.getStyleClass().add("np-legend");
            b.setFocusTraversable(false);
            b.setMnemonicParsing(false);
            b.setOnAction(e -> a.run(w));
            legend.getChildren().add(b);
        }
        info.getStyleClass().add("np-info");
        path.getStyleClass().addAll("np-info", "np-path");
        path.setWrapText(true);
        updateNotice.getStyleClass().addAll("np-info", "np-update");
        updateNotice.textProperty().bind(Updates.NOTICE);
        updateNotice.visibleProperty().bind(Updates.NOTICE.isNotEmpty());
        updateNotice.managedProperty().bind(updateNotice.visibleProperty());
        updateNotice.setOnMouseClicked(e -> Updates.clicked());
        flash.getStyleClass().addAll("np-info", "np-update");
        flash.setWrapText(true);
        flash.setVisible(false);
        flash.managedProperty().bind(flash.visibleProperty());
        flashOff.setOnFinished(e -> flash.setVisible(false));
        var top = new FlowPane(16, 0, flash, updateNotice, info, path);
        top.setMinHeight(Region.USE_PREF_SIZE);
        top.prefWrapLengthProperty().bind(top.widthProperty());
        legend.setMinHeight(Region.USE_PREF_SIZE);
        legend.prefWrapLengthProperty().bind(legend.widthProperty());
        node = new VBox(1, top, legend);
        node.getStyleClass().add("np-status");
        debounce.setOnFinished(e -> refresh());
        recount.setOnFinished(e -> { count(); refresh(); });
        // the caret of whatever editor the active document shows now (Ctrl+E replaces it): no listener to move by hand
        w.active.flatMap(Doc::editorProperty).flatMap(prosefx.notepadfx.editor.Editor::caret).addListener(update);
        w.active.flatMap(Doc::editorProperty).addListener((o, a, b) -> recount.playFromStart());
        w.active.subscribe(this::attach);
    }

    /** A message in the status line for a few seconds. */
    void flash(String text) {
        flash.setText(text);
        flash.setVisible(true);
        flashOff.playFromStart();
    }

    void attach(Doc d) {
        if (doc != null) { doc.lockedProperty().removeListener(update); doc.dirty.removeListener(cleaned); doc.version.removeListener(edited); }
        doc = d;
        facts = "";
        if (d != null) { d.lockedProperty().addListener(update); d.dirty.addListener(cleaned); d.version.addListener(edited); count(); readFacts(); }
        refresh();
    }

    /** Words and characters of the text as the reader sees it (counted by core's Stats, the rule every word count uses). */
    void count() {
        if (doc == null) return;
        var text = doc.editor().countedText();
        words = prosefx.core.editor.Stats.words(text);
        chars = text.length();
    }

    void refresh() {
        if (doc == null) { info.setText(""); path.setText(""); return; }
        var where = doc.editor().where();
        info.setText(String.join("   ",
            doc.dirty.get() ? "● unsaved" : "saved",
            doc.locked() ? "locked" : "",
            where.isEmpty() ? "" : where,
            words + " words",
            chars + " chars",
            facts).replaceAll(" {6,}", "   "));
        path.setText(doc.path.toString());
    }

    void readFacts() {
        var d = doc;
        if (d == null) return;
        var encoding = d.encoding();
        var p = d.path;
        Thread.ofVirtual().start(() -> {
            var f = factsOf(p, encoding);
            javafx.application.Platform.runLater(() -> { if (doc == d) { facts = f; refresh(); } });
        });
    }

    static String factsOf(java.nio.file.Path p, String encoding) {
        try {
            var modified = LocalDateTime.ofInstant(Files.getLastModifiedTime(p).toInstant(), ZoneId.systemDefault());
            return "modified " + WHEN.format(modified) + "   " + size(Files.size(p)) + "   " + encoding;
        } catch (Exception e) {
            return "not on disk";
        }
    }

    static String size(long bytes) {
        return bytes < 1024 ? bytes + " B" : bytes < 1024 * 1024 ? (bytes / 1024) + " KB" : String.format("%.1f MB", bytes / 1048576.0);
    }
}
