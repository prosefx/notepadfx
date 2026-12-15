package prosefx.notepadfx.ui;

import prosefx.notepadfx.sys.*;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;

final class SettingsDialog {
    static void show(MainWindow w) {
        var s = Windows.session;
        var theme = new ChoiceBox<String>();
        theme.getItems().addAll("dark", "light");
        theme.setValue(s.theme());
        var zoom = new Spinner<Integer>(50, 300, (int) Math.round(s.zoom() * 100), 10);
        zoom.setEditable(true);
        var lines = check("Show line numbers in new markdown editors", s.lineNumbers());
        var bullets = check("Outline shows bullets", s.outlineBullets());
        var paras = check("Outline shows paragraphs", s.outlineParagraphs());
        var nav = check("Files panes visible in this window (F7)", w.state.navVisible());
        var toc = check("Outline visible in this window (F8)", w.state.tocVisible());
        var below = check("Outline under the open files in one column (more width for the text); off: a column of its own on the right", s.outlineBelow());
        // asking the registry runs reg.exe twice: done off the UI thread, the two boxes wait for the answer (null: not known yet)
        var menu = check("\"Open with notepadfx\" in Explorer's right-click menu (checking...)", false);
        var assoc = check("Open .md, .markdown and .txt files with notepadfx (Windows asks you to confirm once) (checking...)", false);
        menu.setDisable(true);
        assoc.setDisable(true);
        var was = new Boolean[2];
        Thread.ofVirtual().start(() -> {
            var m = ExplorerMenu.present();
            var a = FileAssoc.present();
            javafx.application.Platform.runLater(() -> {
                was[0] = m;
                was[1] = a;
                for (var box : java.util.List.of(menu, assoc)) { box.setText(box.getText().replace(" (checking...)", "")); box.setDisable(false); }
                menu.setSelected(m);
                assoc.setSelected(a);
            });
        });

        var editor = new TextField(s.externalEditor());
        editor.setPromptText(ExternalEditor.DEFAULT);
        editor.setPrefColumnCount(26);
        editor.setTooltip(new Tooltip("The program that \"Open in the other editor\" starts, with any arguments; the file is added at the end, or where {file} is written."));

        var journal = new TextField(s.journalFolder());
        journal.setPromptText("a folder with one file per day, such as a logseq graph's journals folder");
        journal.setPrefColumnCount(26);
        var journalFile = new TextField(s.journalFile());
        journalFile.setPromptText(Journal.PATTERN);
        journalFile.setTooltip(new Tooltip("The day's file name: yyyy for the year, MM month, dd day, then the extension, for example yyyy_MM_dd.md"));

        var grid = new GridPane(12, 10);
        grid.setPadding(new Insets(16));
        grid.addRow(0, new Label("Theme"), theme);
        grid.addRow(1, new Label("App zoom (%)"), zoom);
        grid.add(new Label("A window can override the app zoom with the - and + buttons in its toolbar."), 0, 2, 2, 1);
        grid.add(lines, 0, 3, 2, 1);
        grid.add(bullets, 0, 4, 2, 1);
        grid.add(paras, 0, 5, 2, 1);
        grid.add(nav, 0, 6, 2, 1);
        grid.add(toc, 0, 7, 2, 1);
        grid.add(below, 0, 14, 2, 1);
        grid.add(menu, 0, 9, 2, 1);
        grid.add(assoc, 0, 10, 2, 1);
        grid.addRow(11, new Label("Other editor"), editor);
        grid.addRow(12, new Label("Journal folder"), journal);
        grid.addRow(13, new Label("Journal file name"), journalFile);
        var check = new Button("Check for updates");
        check.setMnemonicParsing(false);
        check.setOnAction(e -> Updates.checkNow());
        grid.addRow(8, new Label("Version " + Updates.version()), check);

        var label = new Button("Name and colour of this window...");
        label.setMnemonicParsing(false);
        label.setOnAction(e -> WindowLabel.show(w));
        grid.add(label, 0, 15, 2, 1);

        var d = new Dialog<ButtonType>();
        d.initOwner(w.stage);
        d.setTitle("notepadfx settings");
        d.getDialogPane().setContent(grid);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        d.getDialogPane().getStylesheets().add(Theme.css());
        d.getDialogPane().getStyleClass().addAll("np-root", Windows.theme());
        if (d.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

        var themeChanged = !theme.getValue().equals(s.theme());
        s.externalEditor(editor.getText().isBlank() ? ExternalEditor.DEFAULT : editor.getText().strip());
        s.journalFolder(journal.getText().strip()).journalFile(journalFile.getText().isBlank() ? Journal.PATTERN : journalFile.getText().strip());
        s.zoom(zoom.getValue() / 100.0).lineNumbers(lines.isSelected())
            .outlineBullets(bullets.isSelected()).outlineParagraphs(paras.isSelected());
        if (themeChanged) Windows.toggleTheme();
        // registry writes (reg.exe, ie4uinit) off the UI thread too; a box whose state was never read is left alone
        var wantMenu = was[0] != null && menu.isSelected() != was[0] ? (Boolean) menu.isSelected() : null;
        var wantAssoc = was[1] != null && assoc.isSelected() != was[1] ? (Boolean) assoc.isSelected() : null;
        if (wantMenu != null || wantAssoc != null) Thread.ofVirtual().start(() -> {
            if (wantMenu != null) { if (wantMenu) ExplorerMenu.add(InstallPath.installedOrRunning()); else ExplorerMenu.remove(); }
            if (wantAssoc != null) {
                if (!wantAssoc) FileAssoc.remove();
                else if (FileAssoc.add(InstallPath.installedOrRunning()) && !FileAssoc.isDefault()) FileAssoc.openDefaultAppsPage();
            }
        });
        if (nav.isSelected() != w.state.navVisible()) w.toggleNav();
        var layoutChanged = below.isSelected() != Boolean.TRUE.equals(s.outlineBelow());
        s.outlineBelow(below.isSelected());
        if (toc.isSelected() != w.state.tocVisible()) w.toggleToc();
        if (layoutChanged) Windows.ALL.forEach(x -> { x.snapshot(); x.layoutPanes(); });
        Windows.ALL.forEach(x -> { x.area.reapply(); x.toc.rebuild(); });
        Windows.persist();
    }

    static CheckBox check(String text, Boolean value) {
        var c = new CheckBox(text);
        c.setMnemonicParsing(false);
        c.setSelected(Boolean.TRUE.equals(value));
        return c;
    }

    private SettingsDialog() {}
}
