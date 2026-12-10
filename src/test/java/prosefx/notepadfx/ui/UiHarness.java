package prosefx.notepadfx.ui;

import prosefx.notepadfx.doc.Docs;
import prosefx.notepadfx.state.Session;
import prosefx.notepadfx.sys.Home;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.input.KeyCode;

/**
 * Drives the real notepadfx window headless (no screen, no focus taken), step by step, and photographs every step into an HTML report.
 * Run it with a throw-away NOTEPADFX_HOME so the person's own settings and files are never written:
 *   java -Dglass.platform=Headless -Dprism.order=sw -cp target/test-classes;target/classes;<deps> prosefx.notepadfx.ui.UiHarness <outDir> <file> [<file> ...]
 * The files are only read. Each step is a title, an action on the FX thread and a few checks that show in the report as green or red.
 */
public final class UiHarness {
    record Step(String title, String note, String image, List<String> checks) {}

    static final List<Step> STEPS = new ArrayList<>();
    static Path out;
    static List<String> checks = new ArrayList<>();

    public static void main(String[] a) throws Exception {
        out = Files.createDirectories(Path.of(a[0]));
        var files = Arrays.stream(a).skip(1).map(Path::of).filter(Files::isRegularFile).toList();
        Platform.startup(() -> Windows.start(new Session(), List.of()));
        pause(1500);
        var w = fx(() -> Windows.ALL.getFirst());
        fx(() -> { w.stage.setWidth(1280); w.stage.setHeight(820); return null; });
        pause(600);
        fx(() -> { w.placeDividers(); return null; });
        for (var f : files) fx(() -> { Windows.open(f); return null; });
        pause(1500);
        shoot(w, "Opened " + files.size() + " real files", "The tab list groups them by project; the three left panes follow the file that is active (workspace, project, repository).");

        var other = files.isEmpty() ? Optional.<Path>empty() : Optional.of(files.get(files.size() / 2));
        other.ifPresent(f -> { fx(() -> { w.show(Docs.of(f)); return null; }); pause(800); });
        shoot(w, "A file of another project is active", "Its workspace, its project and the Files pane follow the tab.");
        check("a workspace is selected", fx(() -> w.nav.current() != null));

        fx(() -> { var p = w.nav.projects.list.getItems(); if (p.size() > 1) w.nav.projects.list.getSelectionModel().select(1); return null; });
        pause(800);
        shoot(w, "A project clicked in the panes", "Its group in the tab list comes into view and unfolds; nothing is opened.");

        fx(() -> { w.nav.follow(Path.of("C:/user/code/prosefx/notepadfx/pom.xml")); return null; });
        pause(1200);
        shoot(w, "Coding workspace: the prosefx organisation, all files and folders", "The Files pane shows everything; the buttons above the regex box narrow it.");
        fx(() -> { w.nav.files.repos.setSelected(true); return null; });
        pause(2500);
        shoot(w, "Files: Git only", "Only folders that are git repositories (the repos of the organisation), each opening to its own files.");
        fx(() -> { w.nav.files.repos.setSelected(false); w.nav.files.editable.setSelected(true); w.nav.files.recent.setSelected(true); return null; });
        pause(3500);
        shoot(w, "Files: Text and 7d together", "Only text files changed in the last 7 days, and the folders that hold them.");
        fx(() -> { w.nav.files.editable.setSelected(false); w.nav.files.recent.setSelected(false); return null; });
        pause(800);
        fx(() -> { hover(w, true); return null; });
        pause(400);
        shoot(w, "Pointer over a group header", "The count turns into a cross in the same slot.");
        fx(() -> { hover(w, false); return null; });

        var box = fx(() -> NewFileBox.show(w));
        pause(700);
        shootScene(box.getScene(), "The New file box", "S scratch (Enter), J today's journal, F file in a folder, P in the open project when there is one.");
        fx(() -> { press(box, KeyCode.S); return null; });
        pause(800);
        var s1 = ScratchFiles.dir().resolve("scratch___1.md");
        check("scratch 1 exists on disk", Files.exists(s1));
        Files.writeString(s1, "# Call notes with Sam\nthe point is the sentence.");
        fx(() -> { w.reload(Docs.of(s1)); return null; });
        fx(() -> { ScratchFiles.create(w); return null; });
        pause(800);
        var s2 = ScratchFiles.dir().resolve("scratch___2.md");
        check("a second scratch is numbered 2", Files.exists(s2));
        shoot(w, "Two scratch tabs", "Notepadfx Temp, project Scratch, numbered 1 and 2; scratch 1 has text.");

        fx(() -> { Journals.today(w); return null; });
        pause(800);
        shoot(w, "Today's journal (Shift+F1)", "Created in Notepadfx Temp, project Daily, without asking for a folder.");
        check("today's journal file exists", fx(() -> Files.list(ScratchFiles.dailyDir()).count() == 1));

        fx(() -> { w.tabs.remove(Docs.of(s2)); return null; });
        pause(600);
        check("the empty scratch 2 was deleted when its tab closed", !Files.exists(s2));
        check("scratch 1 with text stays", Files.exists(s1));
        check("suggested name from the first line", ScratchFiles.suggest(s1).equals("Call notes with Sam.md"));
        shoot(w, "Closed the empty scratch", "Scratch 2 is gone (empty); scratch 1 stays.");

        var saved = out.resolve("saved-scratch").resolve("Call notes with Sam.md");
        Files.createDirectories(saved.getParent());
        fx(() -> { ScratchFiles.moveTo(w, Docs.of(s1), saved); return null; });
        pause(800);
        check("F2 on a scratch tab: the file moved out of Notepadfx Temp", Files.exists(saved) && !Files.exists(s1));
        check("the tab follows the file", fx(() -> w.tabs.contains(Docs.find(saved).orElseThrow())));
        shoot(w, "Scratch 1 saved as a real file", "After the Save as step the file lives in its own folder and its tab is in that folder's group (the number is gone).");

        var tmpSession = NavPanel.fxtermTemp().resolve("123456").resolve("scratchpad");
        Files.createDirectories(tmpSession);
        var draft = Files.writeString(tmpSession.resolve("reply-draft.md"), "# Reply draft\nfrom a Claude session");
        fx(() -> { Windows.open(draft); return null; });
        pause(800);
        shoot(w, "A Claude session's draft open (Fxterm Temp)", "Group session 123456 under Journals/Scratchpads, workspace Fxterm Temp.");
        var kept = out.resolve("kept").resolve("reply-draft.md");
        Files.createDirectories(kept.getParent());
        fx(() -> { ScratchFiles.moveTo(w, Docs.of(draft), kept); return null; });
        pause(800);
        check("the temp file moved into the project folder", Files.exists(kept) && !Files.exists(draft));
        check("its tab follows it", fx(() -> w.tabs.contains(Docs.find(kept).orElseThrow())));
        shoot(w, "Moved to a project", "Move to a project... took the draft out of Temp; the tab is now in the group of its new folder.");
        Files.deleteIfExists(tmpSession);
        Files.deleteIfExists(tmpSession.getParent());

        fx(() -> { Windows.session.outlineBelow(true); w.layoutPanes(); return null; });
        pause(1000);
        shoot(w, "Outline under the open files (setting)", "One column for the open files and the outline, a vertical split; the right side is free for the text.");
        fx(() -> { Windows.session.outlineBelow(false); w.layoutPanes(); return null; });
        pause(600);

        var groups = fx(() -> w.tabs.rows.stream().filter(r -> r instanceof TabRow.Header).count());
        fx(() -> { w.tabs.rows.stream().filter(r -> r instanceof TabRow.Header).map(r -> (TabRow.Header) r).findFirst().ifPresent(h -> w.tabs.toggle(h.group())); return null; });
        pause(600);
        shoot(w, "First group folded", groups + " groups; the first one shows only its header.");
        fx(() -> { Windows.toggleTheme(); return null; });
        pause(1200);
        shoot(w, "Light theme", "The tinted panes in the light theme: pastel hues, the editor white, the frame a step darker.");
        fx(() -> { Windows.toggleTheme(); return null; });
        report();
        Platform.runLater(() -> System.exit(0));
    }

    static void hover(MainWindow w, boolean on) {
        for (var n : w.tabs.list.lookupAll(".list-cell")) {
            if (n instanceof TabCell c && c.getItem() instanceof TabRow.Header) {
                try { var m = javafx.scene.Node.class.getDeclaredMethod("setHover", boolean.class); m.setAccessible(true); m.invoke(c, on); } catch (Exception e) { throw new RuntimeException(e); }
                return;
            }
        }
    }

    static void press(javafx.stage.Stage box, KeyCode key) {
        for (var n : box.getScene().getRoot().getChildrenUnmodifiable()) if (n instanceof Button b && b.getUserData() == key) { b.fire(); return; }
    }

    static void shoot(MainWindow w, String title, String note) { shootScene(w.stage.getScene(), title, note); }

    static void shootScene(javafx.scene.Scene scene, String title, String note) {
        var name = String.format("%02d.png", STEPS.size() + 1);
        fx(() -> { Snapshots.png(scene, out.resolve(name)); return null; });
        STEPS.add(new Step(title, note, name, List.copyOf(checks)));
        checks = new ArrayList<>();
    }

    static void check(String what, boolean ok) { checks.add((ok ? "PASS " : "FAIL ") + what); }

    static <T> T fx(Callable<T> c) {
        if (Platform.isFxApplicationThread()) { try { return c.call(); } catch (Exception e) { throw new RuntimeException(e); } }
        var f = new FutureTask<>(c);
        Platform.runLater(f);
        try { return f.get(60, TimeUnit.SECONDS); } catch (Exception e) { throw new RuntimeException(e); }
    }

    static void pause(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { /* done */ } }

    static void report() throws Exception {
        var h = new StringBuilder("<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title>notepadfx UI harness</title><style>body{font:15px system-ui;background:#1b1d22;color:#ddd;max-width:1320px;margin:20px auto}h2{margin:28px 0 4px}img{max-width:100%;border:1px solid #555;border-radius:6px}.n{color:#9ab}.p{color:#6c6}.f{color:#f66;font-weight:bold}</style></head><body><h1>notepadfx, driven headless</h1>");
        var n = 0;
        for (var s : STEPS) {
            h.append("<h2>").append(++n).append(". ").append(s.title()).append("</h2><div class=n>").append(s.note()).append("</div>");
            for (var c : s.checks()) h.append("<div class=").append(c.startsWith("PASS") ? "p" : "f").append(">").append(c).append("</div>");
            h.append("<p><img src=\"").append(s.image()).append("\"></p>");
        }
        Files.writeString(out.resolve("report.html"), h.append("</body></html>").toString());
        System.out.println("report: " + out.resolve("report.html"));
        STEPS.forEach(s -> s.checks().forEach(c -> System.out.println(c)));
    }

    private UiHarness() {}
}
