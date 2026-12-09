package prosefx.notepadfx.ui;

import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javafx.application.Platform;
import javafx.scene.image.Image;

/**
 * The icon of a project, kept on disk after the first download so that the list never waits for the network: until the file is
 * there, and when it cannot be fetched, the caller draws a coloured letter instead.
 */
final class IconCache {
    private static final Path DIR = Path.of(System.getProperty("user.home"), ".notepadfx", "icons");
    private static final Set<String> ASKED = ConcurrentHashMap.newKeySet();

    /** The icon if it is on disk now; otherwise null, and a download starts (once) that runs {@code later} on the FX thread when it lands. */
    static Image get(ProjectInfo p, int size, Runnable later) {
        if (p.icon() == null || !p.icon().startsWith("https://")) return null;
        var file = DIR.resolve(Integer.toHexString(p.icon().hashCode()) + ".png");
        if (Files.isRegularFile(file)) return new Image(file.toUri().toString(), size, size, true, true);
        if (ASKED.add(p.icon())) Thread.ofVirtual().start(() -> fetch(p.icon(), file, later));
        return null;
    }

    private static void fetch(String url, Path file, Runnable later) {
        try {
            Files.createDirectories(DIR);
            var req = HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "notepadfx").timeout(java.time.Duration.ofSeconds(15)).build();
            var res = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build().send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() == 200 && res.body().length > 0) {
                var part = file.resolveSibling(file.getFileName() + ".part");
                Files.write(part, res.body());
                Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
                Platform.runLater(later);
            }
        } catch (Exception e) { /* offline: the letter stays */ }
    }

    private IconCache() {}
}
