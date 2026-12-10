package prosefx.notepadfx.ui;

import prosefx.notepadfx.state.Store;
import javafx.application.Platform;

/** Starts the real window from a copy of a real session (NOTEPADFX_HOME holds session.json) and prints how long each stage takes. */
public final class StartupProbe {
    public static void main(String[] a) throws Exception {
        var t0 = System.nanoTime();
        var session = Store.load();
        System.out.println("session loaded: " + (System.nanoTime() - t0) / 1_000_000 + " ms, windows " + session.windows().size() + ", files " + session.windows().stream().mapToInt(w -> w.files().size()).sum());
        var counts = new java.util.concurrent.ConcurrentHashMap<String, Integer>();
        var sampler = new Thread(() -> {
            while (true) {
                try { Thread.sleep(100); } catch (InterruptedException e) { return; }
                for (var e : Thread.getAllStackTraces().entrySet()) {
                    if (!e.getKey().getName().equals("JavaFX Application Thread")) continue;
                    var frames = e.getValue();
                    var mine = java.util.Arrays.stream(frames).filter(x -> x.getClassName().startsWith("prosefx.")).limit(3).map(x -> x.getClassName().replace("prosefx.notepadfx.", "") + "." + x.getMethodName() + ":" + x.getLineNumber()).toList();
                    var top = frames.length > 0 ? frames[0].getClassName() + "." + frames[0].getMethodName() : "?";
                    counts.merge(top + "  <-  " + String.join(" < ", mine), 1, Integer::sum);
                }
            }
        }, "sampler");
        sampler.setDaemon(true);
        sampler.start();
        Platform.startup(() -> {
            var t1 = System.nanoTime();
            Windows.start(session, java.util.List.of());
            System.out.println("Windows.start on the FX thread: " + (System.nanoTime() - t1) / 1_000_000 + " ms");
            Platform.runLater(() -> {
                System.out.println("first pulse after start: " + (System.nanoTime() - t0) / 1_000_000 + " ms since the session was read");
                counts.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(14).forEach(x -> System.out.println(x.getValue() + "  " + x.getKey()));
                System.exit(0);
            });
        });
    }
}
