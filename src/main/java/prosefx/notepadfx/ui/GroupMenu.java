package prosefx.notepadfx.ui;

import javafx.scene.control.ContextMenu;

import static prosefx.notepadfx.ui.FileMenu.item;

/** The menu of a project's header (right click). */
final class GroupMenu {

    static ContextMenu of(TabStrip s, TabRow.Header h) {
        var docs = s.docsOf(h.group());
        var menu = new ContextMenu();
        var dir = h.project().dir();
        if (dir != null) menu.getItems().add(item("New file in " + h.project().name() + "...", () -> NewFiles.inFolder(s.w, dir, "untitled.md")));
        menu.getItems().add(item("New scratch file", () -> ScratchFiles.create(s.w)));
        menu.getItems().add(new javafx.scene.control.SeparatorMenuItem());
        menu.getItems().addAll(
            item(h.folded() ? "Unfold" : "Fold", () -> s.toggle(h.group())),
            item("Close the tabs of " + h.project().name(), () -> { if (Prompts.confirmClose(s.w, docs)) docs.forEach(s::remove); }),
            item("Move to a new window", () -> Windows.tearOffGroup(docs, s.w.stage.getX() + 80, s.w.stage.getY() + 60)));
        return menu;
    }

    /** The menu of a PRP that is not open (its dimmed row). */
    static ContextMenu ghost(TabStrip s, TabRow.Ghost g) {
        return new ContextMenu(item("Open", () -> s.openGhost(g)), item("New file of this PRP...", () -> NewFiles.prpFile(s.w, g.file())));
    }

    private GroupMenu() {}
}
