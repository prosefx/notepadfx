package prosefx.notepadfx.ui;

import java.util.*;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/** The name and the colour a window goes by, so its taskbar button can be told from the others. Every window has a colour from the start. */
final class WindowLabel {
    static final List<String> COLOURS = List.of("#3b6fd6", "#c0622b", "#2b8a5a", "#9a4fc4", "#c23b4e", "#1f8a9a", "#8a7a1f", "#c2487a");

    /** A colour no open window has; when all are taken, the one taken least. */
    static String unused(List<String> taken) {
        return COLOURS.stream().min(Comparator.comparingInt(c -> Collections.frequency(taken, c))).orElseThrow();
    }

    static void show(MainWindow w) {
        var name = new TextField(w.state.name() == null ? "" : w.state.name());
        name.setPromptText("shown first in the title and on the taskbar");
        var group = new ToggleGroup();
        var swatches = new HBox(8);
        for (var c : COLOURS) swatches.getChildren().add(swatch(group, c, new Circle(9, Color.web(c)), c.equalsIgnoreCase(w.state.colour())));
        swatches.getChildren().add(swatch(group, "", new Label("none"), w.state.colour() == null || w.state.colour().isBlank()));
        var box = new VBox(10, new Label("Name"), name, new Label("Colour (Tab, then the arrow keys)"), swatches);
        box.setPadding(new Insets(10));
        var d = new Dialog<ButtonType>();
        d.initOwner(w.stage);
        d.setTitle("Name and colour of this window");
        d.getDialogPane().setContent(box);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        d.getDialogPane().getStylesheets().add(Theme.css());
        d.getDialogPane().getStyleClass().addAll("np-root", Windows.theme());
        d.setOnShown(e -> name.requestFocus());
        if (d.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK)
            w.label(name.getText().strip(), group.getSelectedToggle() == null ? "" : (String) group.getSelectedToggle().getUserData());
    }

    private static RadioButton swatch(ToggleGroup group, String colour, javafx.scene.Node look, boolean chosen) {
        var b = new RadioButton();
        b.setGraphic(look);
        b.setUserData(colour);
        b.setToggleGroup(group);
        b.setSelected(chosen);
        return b;
    }

    private WindowLabel() {}
}
