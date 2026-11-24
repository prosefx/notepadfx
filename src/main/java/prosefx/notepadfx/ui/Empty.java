package prosefx.notepadfx.ui;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

final class Empty {
    static VBox view() {
        var title = new Label("No file is open");
        title.getStyleClass().add("np-empty-title");
        var hint = new Label("F12 open a file    F7 files panes    F10 new window\nDouble-click a file in Files, or drop a tab here from another window.");
        hint.getStyleClass().add("np-empty-hint");
        var box = new VBox(10, title, hint);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("np-empty");
        return box;
    }

    /** In place of the editor for a file that could not be read: nothing to type into, so nothing can be saved over it. */
    static VBox unreadable(String name, String why) {
        var title = new Label("Could not read " + name + ": " + why);
        title.getStyleClass().add("np-empty-title");
        title.setWrapText(true);
        var hint = new Label("Its text is not shown, so nothing can be saved over it.\nF5 tries again (once the other program lets go of it, say). The file itself is untouched.");
        hint.getStyleClass().add("np-empty-hint");
        var box = new VBox(10, title, hint);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("np-empty");
        return box;
    }

    private Empty() {}
}
