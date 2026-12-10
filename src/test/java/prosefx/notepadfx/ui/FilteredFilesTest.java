package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.*;
import javafx.scene.control.TreeItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class FilteredFilesTest {
    static Path file(Path root, String rel) throws Exception {
        var f = root.resolve(rel);
        Files.createDirectories(f.getParent());
        return Files.writeString(f, "x");
    }

    static List<String> names(TreeItem<Path> t, Path root) {
        var out = new ArrayList<String>();
        walk(t, root, out);
        Collections.sort(out);
        return out;
    }

    static void walk(TreeItem<Path> t, Path root, List<String> out) {
        for (var c : t.getChildren()) { out.add(root.relativize(c.getValue()).toString().replace('\\', '/')); if (!(c instanceof FileTreeItem)) walk(c, root, out); }
    }

    @Test void gitReposAndProjectsAreFoundBelowAndOnlyTheyShow(@TempDir Path t) throws Exception {
        Files.createDirectories(t.resolve("org/repo1/.git"));
        file(t, "org/repo1/a.md");
        file(t, "org/plain/b.md");
        file(t, "org/proj1/prp/proj.json");
        var repos = FilteredFiles.build(t, new FileFilter(true, false, false, false, false, false), s -> true, false, Set.of());
        assertEquals(List.of("org", "org/repo1"), names(repos, t));
        var projects = FilteredFiles.build(t, new FileFilter(false, true, false, false, false, false), s -> true, false, Set.of());
        assertEquals(List.of("org", "org/proj1"), names(projects, t));
    }

    @Test void editableKeepsTextFilesAndTheFoldersThatHoldThem(@TempDir Path t) throws Exception {
        file(t, "docs/a.md");
        file(t, "docs/pic.png");
        file(t, "bin/tool.exe");
        var r = FilteredFiles.build(t, new FileFilter(false, false, true, false, false, false), s -> true, false, Set.of());
        assertEquals(List.of("docs", "docs/a.md"), names(r, t));
    }

    @Test void openOnlyAndRegexAndFoldersOnly(@TempDir Path t) throws Exception {
        var a = file(t, "p/a.md");
        file(t, "p/b.md");
        file(t, "q/c.txt");
        var open = FilteredFiles.build(t, new FileFilter(false, false, false, true, false, false), s -> true, false, Set.of(a.toAbsolutePath().normalize()));
        assertEquals(List.of("p", "p/a.md"), names(open, t));
        var rx = FilteredFiles.build(t, FileFilter.NONE, s -> s.contains("c."), true, Set.of());
        assertEquals(List.of("q", "q/c.txt"), names(rx, t));
        var dirs = FilteredFiles.build(t, new FileFilter(false, false, false, false, false, true), s -> true, false, Set.of());
        assertEquals(List.of("p", "q"), names(dirs, t));
    }

    @Test void withNothingOnTheTreeIsTheFolderItself(@TempDir Path t) {
        assertTrue(FilteredFiles.build(t, FileFilter.NONE, s -> true, false, Set.of()) instanceof FileTreeItem);
    }

    @Test void whatNotepadfxCanEdit() {
        assertTrue(FileFilter.isEditable(Path.of("a.MD")));
        assertTrue(FileFilter.isEditable(Path.of("README")));
        assertTrue(FileFilter.isEditable(Path.of("Main.java")));
        assertFalse(FileFilter.isEditable(Path.of("photo.jpg")));
        assertFalse(FileFilter.isEditable(Path.of("tool.exe")));
    }
}
