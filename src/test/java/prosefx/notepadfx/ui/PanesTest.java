package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import prosefx.notepadfx.doc.Docs;
import prosefx.notepadfx.state.*;

import static org.junit.jupiter.api.Assertions.*;

/** The five panes: folding, filters, and following the file on screen. Headless JavaFX. */
class PanesTest {

    static MainWindow w;
    @TempDir static Path code;
    static Path one, two, plain;

    @BeforeAll static void boot() throws Exception {
        System.setProperty("glass.platform", "Headless");
        System.setProperty("prism.order", "sw");
        var ready = new CountDownLatch(1);
        try { Platform.startup(ready::countDown); } catch (IllegalStateException again) { ready.countDown(); }
        ready.await(10, TimeUnit.SECONDS);
        one = file("repo/src/deep/one.txt");
        two = file("other/docs/two.txt");
        plain = file("plain/three.txt");
        Files.createDirectories(code.resolve("repo/.git"));
        Files.createDirectories(code.resolve("other/prp"));
        fx(() -> {
            Windows.session = new Session();
            Windows.standalone = true;
            Workspaces.add(code);
            w = new MainWindow(new WindowState());
            Windows.ALL.add(w);
            w.stage.show();
            return null;
        });
        settle();
        fx(() -> { w.show(Docs.of(one)); w.show(Docs.of(two)); return null; });
        settle();
    }

    @AfterAll static void end() throws Exception { hide(w); fx(() -> { Workspaces.LIST.clear(); return null; }); }

    /** Not close(): closing the last window ends the app, and with it the JavaFX of the tests that follow. */
    static void hide(MainWindow x) throws Exception { fx(() -> { x.nav.workspaces.dispose(); Windows.ALL.remove(x); x.stage.hide(); return null; }); }

    static Path file(String at) throws Exception {
        var p = code.resolve(at);
        Files.createDirectories(p.getParent());
        return Files.writeString(p, "text\n").toAbsolutePath().normalize();
    }

    static <T> T fx(Callable<T> c) throws Exception {
        var f = new FutureTask<>(c);
        Platform.runLater(f);
        return f.get(15, TimeUnit.SECONDS);
    }

    static void settle() throws Exception { for (var k = 0; k < 5; k++) { fx(() -> { w.root.applyCss(); w.root.layout(); return null; }); Thread.sleep(50); } }

    static void until(Callable<Boolean> c) throws Exception {
        for (var k = 0; k < 100; k++) { if (fx(c)) return; Thread.sleep(50); }
        fail("did not happen within 5 s");
    }

    static double[] heights() throws Exception {
        return fx(() -> new double[]{w.nav.workspaces.node.getHeight(), w.nav.projects.node.getHeight(), w.nav.files.node.getHeight()});
    }

    static void fold(VBox pane, String key) throws Exception { fx(() -> { Section.fold(pane, key, w); return null; }); settle(); }

    @Test void aFoldedPaneShrinksToItsTitleAndGetsItsHeightBack() throws Exception {
        for (var k = 0; k < 3; k++) {
            var pane = List.of(w.nav.workspaces.node, w.nav.projects.node, w.nav.files.node).get(k);
            var key = List.of("workspaces", "projects", "files").get(k);
            var before = heights();
            fold(pane, key);
            var folded = heights();
            assertTrue(folded[k] < 45, key + " folded is " + folded[k] + " px high");
            assertTrue(before[k] > 100, key + " was " + before[k]);
            fold(pane, key);
            assertArrayEquals(before, heights(), 2, key + ": the heights did not come back");
        }
    }

    @Test void twoFoldedPanesComeBackInAnyOrder() throws Exception {
        var before = heights();
        fold(w.nav.workspaces.node, "workspaces");
        fold(w.nav.projects.node, "projects");
        assertTrue(heights()[0] < 45 && heights()[1] < 45, Arrays.toString(heights()));
        assertTrue(heights()[2] > before[2] + 100, "the Files pane takes the room");
        fold(w.nav.workspaces.node, "workspaces");
        fold(w.nav.projects.node, "projects");
        assertArrayEquals(before, heights(), 2);
    }

    @Test void whatIsSavedWhileFoldedIsTheNormalHeightAndAWindowOpensFolded() throws Exception {
        var normal = fx(() -> w.nav.node.getDividerPositions());
        fold(w.nav.projects.node, "projects");
        var saved = fx(() -> List.copyOf(w.snapshot().navSplit()));
        assertEquals(normal[0], saved.get(0), 0.01);
        assertEquals(normal[1], saved.get(1), 0.01);
        assertTrue(fx(() -> w.state.collapsed().contains("projects")));
        fold(w.nav.projects.node, "projects");
        var other = fx(() -> { var x = new MainWindow(new WindowState().collapsed(new ArrayList<>(List.of("projects"))).navSplit(new ArrayList<>(saved))); x.stage.show(); return x; });
        Thread.sleep(300);
        assertTrue(fx(() -> other.nav.projects.node.getHeight()) < 45);
        fx(() -> { Section.fold(other.nav.projects.node, "projects", other); return null; });
        Thread.sleep(300);
        assertTrue(fx(() -> other.nav.projects.node.getHeight()) > 100, "unfolds to its saved height");
        hide(other);
    }

    @Test void theOpenFilesAndTheOutlineFoldToo() throws Exception {
        var before = fx(() -> new double[]{w.tabs.node.getHeight(), w.toc.node.getHeight()});
        fold(w.toc.node, "outline");
        assertTrue(fx(() -> w.toc.node.getHeight()) < 45);
        assertTrue(fx(() -> w.tabs.node.getHeight()) > before[0] + 50);
        fold(w.toc.node, "outline");
        fold(w.tabs.node, "open");
        assertTrue(fx(() -> w.tabs.node.getHeight()) < 45);
        fold(w.tabs.node, "open");
        assertArrayEquals(before, fx(() -> new double[]{w.tabs.node.getHeight(), w.toc.node.getHeight()}), 2);
    }

    @Test void everyPaneFollowsTheFileOnScreen() throws Exception {
        for (var f : List.of(one, two, one)) {
            fx(() -> { w.show(Docs.of(f)); return null; });
            settle();
            assertTrue(fx(() -> w.nav.workspaces.list.getSelectionModel().getSelectedItem() instanceof WorkspaceCatalog.Ws ws && f.startsWith(ws.dir())), "workspace of " + f);
            assertTrue(fx(() -> f.startsWith(w.nav.projects.list.getSelectionModel().getSelectedItem())), "project of " + f);
            assertEquals(f, fx(() -> { var i = w.nav.files.tree.getSelectionModel().getSelectedItem(); return i == null ? null : i.getValue(); }));
            assertEquals(f, fx(() -> ((TabRow.Tab) w.tabs.list.getSelectionModel().getSelectedItem()).path()));
        }
    }

    static List<String> projects() throws Exception { return fx(() -> w.nav.projects.list.getItems().stream().map(p -> p.getFileName().toString()).sorted().toList()); }

    static void press(ToggleButton b, boolean on) throws Exception { fx(() -> { b.setSelected(on); return null; }); settle(); }

    @Test void theProjectsPaneShowsOnlyWhatItsButtonsAsk() throws Exception {
        var p = w.nav.projects;
        assertEquals(List.of("other", "plain", "repo"), projects());
        press(p.openOnly, true);
        assertEquals(List.of("other", "repo"), projects());
        press(p.openOnly, false);
        press(p.repos, true);
        until(() -> p.list.getItems().size() == 1);
        assertEquals(List.of("repo"), projects());
        press(p.repos, false);
        press(p.projects, true);
        until(() -> p.list.getItems().size() == 1);
        assertEquals(List.of("other"), projects());
        press(p.projects, false);
        assertTrue(fx(() -> w.state.paneFilters().isEmpty()));
    }

    static List<String> workspaces() throws Exception {
        return fx(() -> w.nav.workspaces.list.getItems().stream().filter(x -> x instanceof WorkspaceCatalog.Ws).map(x -> ((WorkspaceCatalog.Ws) x).name()).toList());
    }

    @Test void theWorkspacesPaneHidesWhatHasNothingOpenAndFiltersByName() throws Exception {
        var p = w.nav.workspaces;
        var all = workspaces();
        assertTrue(all.size() > 1, "" + all);
        press(p.openOnly, true);
        assertEquals(1, workspaces().size(), "" + workspaces());
        assertTrue(fx(() -> w.state.paneFilters().contains("ws-open")), "kept with the window");
        press(p.openOnly, false);
        fx(() -> { p.filter.setText("^" + java.util.regex.Pattern.quote(all.getLast()) + "$"); return null; });
        settle();
        assertEquals(List.of(all.getLast()), workspaces());
        fx(() -> { p.filter.clear(); return null; });
        press(p.kinds.get(WorkspaceCatalog.Kind.JOURNAL), true);
        assertTrue(fx(() -> p.list.getItems().stream().allMatch(x -> x instanceof WorkspacePane.Band b ? b.kind() == WorkspaceCatalog.Kind.JOURNAL : ((WorkspaceCatalog.Ws) x).kind() == WorkspaceCatalog.Kind.JOURNAL)));
        press(p.kinds.get(WorkspaceCatalog.Kind.JOURNAL), false);
        assertEquals(all, workspaces());
    }

    @Test void theGlowIsOnTheFileOnScreenNotOnTheSelectedRow() throws Exception {
        fx(() -> { w.show(Docs.of(two)); return null; });
        settle();
        Callable<List<String>> glowing = () -> w.tabs.list.lookupAll(".list-cell").stream().filter(n -> n.getEffect() != null).map(n -> ((TabCell) n).getItem()).map(r -> r instanceof TabRow.Tab t ? t.path().getFileName().toString() : "header").toList();
        assertEquals(List.of("two.txt"), fx(glowing));
        fx(() -> { w.tabs.list.getSelectionModel().select(0); return null; }); // a project's header line
        settle();
        assertEquals(List.of("two.txt"), fx(glowing));
    }

    @Test void aWindowsNameComesFirstAndEveryWindowGetsItsOwnColour() throws Exception {
        fx(() -> { w.show(Docs.of(one)); w.label("Letters", "#c0622b"); return null; });
        assertTrue(fx(() -> w.stage.getTitle()).startsWith("Letters | "), w.stage.getTitle());
        fx(() -> { w.label("", ""); return null; });
        assertFalse(fx(() -> w.stage.getTitle()).startsWith("notepadfx"), "the first letters tell the windows apart: " + w.stage.getTitle());
        var taken = new ArrayList<String>();
        for (var c : WindowLabel.COLOURS) taken.add(WindowLabel.unused(taken));
        assertEquals(new HashSet<>(WindowLabel.COLOURS), new HashSet<>(taken));
        assertNotNull(WindowLabel.unused(taken));
    }
}
