package prosefx.notepadfx.ui;

import prosefx.notepadfx.doc.Doc;
import prosefx.notepadfx.sys.Home;
import java.nio.file.Path;
import javafx.stage.FileChooser;

/** Moves a file out of where it was made (a scratch tab, a Claude session's temp folder, anywhere) into a project folder the person chooses, and its tab follows. */
final class KeepFile {

    static void move(MainWindow w, Doc d) {
        if (ScratchFiles.is(d.path)) { ScratchFiles.finalise(w, d); return; }
        var fc = new FileChooser();
        fc.setTitle("Move " + d.name() + " to a project");
        var start = Prompts.startFolder(w);
        if (start != null && !temporary(start)) fc.setInitialDirectory(start.toFile());
        fc.setInitialFileName(d.name());
        var f = fc.showSaveDialog(w.stage);
        if (f != null) ScratchFiles.moveTo(w, d, f.toPath());
    }

    /** Notepadfx's own journal folder and the Claude temp folder are where files are KEPT FROM, so the box never opens there. */
    static boolean temporary(Path p) {
        var d = p.toAbsolutePath().normalize();
        return d.startsWith(Home.dir().resolve("journals").toAbsolutePath().normalize()) || d.startsWith(NavPanel.fxtermTemp());
    }

    private KeepFile() {}
}
