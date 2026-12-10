package prosefx.notepadfx.ui;

import java.nio.file.Path;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/** A project of the list: its name (a journal workspace's own words: Daily, Scratch), in bold with the number of open tabs when something is open in it. */
final class ProjectCell extends ListCell<Path> {
    final ProjectPane pane;

    ProjectCell(ProjectPane pane) { this.pane = pane; }

    @Override
    protected void updateItem(Path p, boolean empty) {
        super.updateItem(p, empty);
        setText(null);
        setGraphic(null);
        setTooltip(null);
        if (empty || p == null) return;
        var info = pane.info.get(p);
        var name = new Label(info == null ? p.getFileName().toString() : info.label());
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        var pi = ProjectInfo.at(p);
        var img = IconLibrary.forDir(p, 16);
        javafx.scene.Node icon;
        if (img != null) icon = new javafx.scene.image.ImageView(img);
        else {
            var letter = new Label(name.getText().substring(0, 1).toUpperCase());
            letter.setMinSize(16, 16);
            letter.setAlignment(Pos.CENTER);
            letter.setStyle("-fx-background-color: " + new ProjectInfo(p, name.getText(), null, pi == null ? null : pi.uuid()).color() + "; -fx-text-fill: white; -fx-font-size: 10px; -fx-font-weight: bold; -fx-background-radius: 4;");
            icon = letter;
        }
        var box = new HBox(6, icon, name, spacer);
        if (info != null && info.open() > 0) {
            name.setStyle("-fx-font-weight: bold;");
            var n = new Label(String.valueOf(info.open()));
            n.getStyleClass().add("np-dirty");
            box.getChildren().add(n);
        }
        box.setAlignment(Pos.CENTER_LEFT);
        setGraphic(box);
        setTooltip(new Tooltip(p.toString()));
    }
}
