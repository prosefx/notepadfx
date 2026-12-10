package prosefx.notepadfx.ui;

import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.stage.*;

/** The New file box: a scratch tab (the default), today's journal, or a named file in a folder; one key each. */
final class NewFileBox {

    static Stage show(MainWindow w) {
        var stage = new Stage();
        stage.initOwner(w.stage);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle("New file");
        var box = new VBox(8);
        box.setPadding(new Insets(14));
        var d = w.active.get();
        var project = d == null ? ProjectInfo.NONE : ProjectInfo.of(d.path);
        var here = project.dir() != null && !ScratchFiles.is(d.path) && !d.path.toAbsolutePath().normalize().startsWith(ScratchFiles.dir().toAbsolutePath().normalize().getParent()) ? project : null;
        var scene = new Scene(box, 420, here == null ? 190 : 250);
        scene.getStylesheets().add(Theme.css());
        box.getStyleClass().addAll("np-root", Windows.theme());
        if (here != null) box.getChildren().add(choice(stage, KeyCode.P, "P", "New file in " + here.name() + "...", () -> NewFiles.inFolder(w, here.dir(), "untitled.md")));
        box.getChildren().addAll(
            choice(stage, KeyCode.S, "S", "Scratch: an empty tab, numbered", () -> ScratchFiles.create(w)),
            choice(stage, KeyCode.J, "J", "Today's journal", () -> Journals.today(w)),
            choice(stage, KeyCode.F, "F", "File in a folder...", () -> { var p = Prompts.newFile(w); if (p != null) Windows.open(p); }));
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) { stage.close(); e.consume(); return; }
            for (var n : box.getChildren()) if (n instanceof Button b && b.getUserData() == e.getCode()) { b.fire(); e.consume(); return; }
            if (e.getCode() == KeyCode.ENTER) { for (var n : box.getChildren()) if (n instanceof Button b && b.getUserData() == KeyCode.S) { b.fire(); e.consume(); return; } }
        });
        stage.setScene(scene);
        stage.show();
        return stage;
    }

    private static Button choice(Stage stage, KeyCode key, String letter, String text, Runnable run) {
        var b = new Button(letter + "    " + text);
        b.setUserData(key);
        b.setMinHeight(44);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        b.setFocusTraversable(false);
        b.setOnAction(e -> { stage.close(); run.run(); });
        return b;
    }

    private NewFileBox() {}
}
