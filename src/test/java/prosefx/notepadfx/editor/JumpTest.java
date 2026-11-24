package prosefx.notepadfx.editor;

import java.util.concurrent.*;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.skin.TextAreaSkin;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

/** A jump in the plain-text editor (outline, file:line) shows its line, also when long lines wrap (the source view). Headless JavaFX. */
class JumpTest {

    @BeforeAll static void boot() throws Exception {
        System.setProperty("glass.platform", "Headless");
        System.setProperty("prism.order", "sw");
        var ready = new CountDownLatch(1);
        try { Platform.startup(ready::countDown); } catch (IllegalStateException again) { ready.countDown(); }
        ready.await(10, TimeUnit.SECONDS);
    }

    static <T> T fx(Callable<T> c) throws Exception {
        var f = new FutureTask<>(c);
        Platform.runLater(f);
        return f.get(15, TimeUnit.SECONDS);
    }

    /** Lines 1-40 wrap many times each (one paragraph per line, as in the source view), the rest are short. */
    static String text() {
        var sb = new StringBuilder();
        for (var i = 1; i <= 40; i++) sb.append("long ").append(i).append(" ").append("word ".repeat(120)).append('\n');
        for (var i = 41; i <= 120; i++) sb.append("short line ").append(i).append('\n');
        return sb.toString();
    }

    static boolean visible(TextEditor e, int pos) {
        var b = ((TextAreaSkin) e.area.getSkin()).getCharacterBounds(pos);
        var view = e.area.lookup(".scroll-pane").getLayoutBounds();
        return b != null && b.getMinY() >= -1 && b.getMaxY() <= view.getHeight() + 1;
    }

    @Test void goToShowsTheLineWhenLinesWrap() throws Exception {
        var e = fx(() -> {
            var ed = new TextEditor();
            ed.load(text());
            var stage = new Stage();
            stage.setScene(new Scene(new StackPane(ed.node()), 500, 300));
            stage.show();
            return ed;
        });
        for (var line : new int[] {30, 45, 100}) {
            fx(() -> { e.goTo(line - 1); return null; });
            var pos = fx(() -> e.area.getCaretPosition());
            assertTrue(fx(() -> visible(e, pos)), "line " + line + " is in view after the jump");
        }
        assertTrue(fx(() -> e.selectLines(35, 35)), "selectLines");
        var sel = fx(() -> e.area.getSelection().getStart());
        assertTrue(fx(() -> visible(e, sel)), "line 35 is in view after selectLines");
    }
}
