package prosefx.notepadfx.ui;

import prosefx.notepadfx.doc.Doc;
import java.io.File;
import java.nio.file.Path;
import java.util.*;
import javafx.scene.control.*;
import javafx.stage.*;

final class Prompts {
    static Path lastDir;

    static List<Path> openFiles(MainWindow w) {
        try {
            var fc = new FileChooser();
            fc.setTitle("Open");
            var start = startFolder(w);
            if (start != null) fc.setInitialDirectory(start.toFile());
            // all files first: a file of another kind (jsonl, java, log) must not be hidden by the default filter
            fc.getExtensionFilters().addAll(new FileChooser.ExtensionFilter("All files", "*.*"),
                new FileChooser.ExtensionFilter("Markdown and text", "*.md", "*.markdown", "*.txt"));
            var files = fc.showOpenMultipleDialog(w.stage);
            if (files == null || files.isEmpty()) return List.of();
            lastDir = files.getFirst().getParentFile().toPath();
            return files.stream().map(File::toPath).toList();
        } catch (RuntimeException e) {
            error(w, "Could not show the Open dialog", e);
            return List.of();
        }
    }

    /** Where the Open dialog starts: the last folder used, else the folder of the file being edited; never one that is gone (the dialog would fail to open). */
    static Path startFolder(MainWindow w) {
        var d = w.active.get();
        for (var p : new Path[]{lastDir, d == null ? null : d.path.getParent()})
            if (p != null && java.nio.file.Files.isDirectory(p)) return p;
        return null;
    }

    static Path newFile(MainWindow w) {
        var fc = new FileChooser();
        fc.setTitle("New file");
        var here = w.active.get() != null ? w.active.get().path.getParent() : w.state.project() != null ? Path.of(w.state.project()) : lastDir;
        if (here != null && here.toFile().isDirectory()) fc.setInitialDirectory(here.toFile());
        fc.setInitialFileName("untitled.md");
        var f = fc.showSaveDialog(w.stage);
        if (f == null) return null;
        try {
            if (!f.exists()) java.nio.file.Files.createFile(f.toPath());
            lastDir = f.getParentFile().toPath();
            return f.toPath();
        } catch (Exception e) {
            error(w, "Could not create " + f.getName(), e);
            return null;
        }
    }

    static Path chooseDir(MainWindow w, String title) {
        var dc = new DirectoryChooser();
        dc.setTitle(title);
        if (lastDir != null) dc.setInitialDirectory(lastDir.toFile());
        var f = dc.showDialog(w.stage);
        if (f != null) lastDir = f.toPath();
        return f == null ? null : f.toPath();
    }

    static void save(MainWindow w, Doc d) {
        if (d == null) return;
        if (ScratchFiles.is(d.path)) { ScratchFiles.finalise(w, d); return; }
        try {
            if (!d.writableNow()) switch (disagreement(w, d)) {
                case MINE -> d.keepMine();
                case DISK -> { d.takeDisk(); return; }
                case CANCEL -> { return; }
            }
            d.save();
        } catch (Exception e) { error(w, "Could not save " + d.name(), e); }
    }

    enum Pick { MINE, DISK, CANCEL }

    static Pick disagreement(MainWindow w, Doc d) {
        var mine = new ButtonType("Keep mine", ButtonBar.ButtonData.YES);
        var disk = new ButtonType("Take disk", ButtonBar.ButtonData.NO);
        var a = alert(w, Alert.AlertType.CONFIRMATION, d.name() + " was changed on disk after it was opened here, and the text differs from the text in the editor.\n- is the line on disk, + is the line here.", mine, disk, ButtonType.CANCEL);
        a.setTitle("Disk and editor disagree");
        var area = new TextArea(LineDiff.of(d.diskText(), d.text()));
        area.setEditable(false);
        area.setStyle("-fx-font-family: monospace;");
        area.setPrefSize(900, 420);
        a.getDialogPane().setContent(new javafx.scene.layout.VBox(8, new Label(a.getContentText()), area));
        a.setResizable(true);
        ((Button) a.getDialogPane().lookupButton(mine)).setDefaultButton(false); // a stray Enter must not overwrite the newer file
        ((Button) a.getDialogPane().lookupButton(ButtonType.CANCEL)).setDefaultButton(true);
        var r = a.showAndWait().orElse(ButtonType.CANCEL);
        return r == mine ? Pick.MINE : r == disk ? Pick.DISK : Pick.CANCEL;
    }

    static boolean confirmClose(MainWindow w, List<Doc> docs) {
        for (var d : docs) {
            if (!d.dirty.get()) continue;
            if (ScratchFiles.is(d.path)) { try { d.save(); } catch (Exception e) { error(w, "Could not keep " + d.name(), e); return false; } continue; }
            w.show(d);
            var save = new ButtonType("Save", ButtonBar.ButtonData.YES);
            var discard = new ButtonType("Discard", ButtonBar.ButtonData.NO);
            var a = alert(w, Alert.AlertType.CONFIRMATION, d.name() + " has unsaved changes.", save, discard, ButtonType.CANCEL);
            var r = a.showAndWait().orElse(ButtonType.CANCEL);
            if (r == ButtonType.CANCEL) return false;
            if (r == save) { save(w, d); if (d.dirty.get()) return false; }
        }
        return true;
    }

    static String ask(MainWindow w, String title, String label, String initial) {
        var d = new TextInputDialog(initial);
        d.initOwner(w.stage);
        d.setTitle(title);
        d.setHeaderText(null);
        d.setContentText(label);
        return d.showAndWait().orElse(null);
    }

    static boolean yes(MainWindow w, String title, String text) {
        var a = alert(w, Alert.AlertType.CONFIRMATION, text, ButtonType.OK, ButtonType.CANCEL);
        a.setTitle(title);
        return a.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    static void error(MainWindow w, String text, Exception e) {
        alert(w, Alert.AlertType.ERROR, text + (e == null ? "" : "\n" + e.getMessage()), ButtonType.OK).showAndWait();
    }

    static Alert alert(MainWindow w, Alert.AlertType type, String text, ButtonType... buttons) {
        var a = new Alert(type, text, buttons);
        a.initOwner(w.stage);
        a.setHeaderText(null);
        a.getDialogPane().getStylesheets().add(Theme.css());
        a.getDialogPane().getStyleClass().addAll("np-root", Windows.theme());
        return a;
    }

    private Prompts() {}
}
