package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.function.Predicate;
import javafx.scene.control.TreeItem;

/** Builds the tree of the Files pane for the buttons and the regex box. Without any of them the tree is the folder itself, read as it is opened. */
final class FilteredFiles {
    static final int MAX = 4000, DEPTH = 10, FIND_DEPTH = 4;

    private final FileFilter f;
    private final Predicate<String> name;
    private final boolean regex;
    private final Set<Path> open;
    private final Instant now = Instant.now();
    private int count;

    private FilteredFiles(FileFilter f, Predicate<String> name, boolean regex, Set<Path> open) {
        this.f = f;
        this.name = name;
        this.regex = regex;
        this.open = open;
    }

    static TreeItem<Path> build(Path root, FileFilter f, Predicate<String> name, boolean regex, Set<Path> open) {
        var b = new FilteredFiles(f, name, regex, open);
        if (!f.any() && !regex) return new FileTreeItem(root);
        var top = new TreeItem<>(root);
        top.setExpanded(true);
        if (f.onFolders()) b.folders(top, root, 0);
        else b.walk(top, root, 0);
        return top;
    }

    private boolean fileFilters() { return f.onFiles() || regex; }

    /** The repositories or projects below: ancestors are shown only on the way to one; what is inside a match is its own folder, whole or filtered. */
    private boolean folders(TreeItem<Path> parent, Path dir, int depth) {
        var any = false;
        for (var e : FileTreeItem.entries(dir)) {
            var p = e.path();
            if (!e.dir() || count >= MAX) continue;
            if (f.folderMatches(p)) {
                TreeItem<Path> item;
                if (fileFilters()) { item = new TreeItem<>(p); item.setExpanded(true); if (!walk(item, p, 0)) continue; }
                else item = new FileTreeItem(p);
                parent.getChildren().add(item);
                count++;
                any = true;
            } else if (depth < FIND_DEPTH) {
                var item = new TreeItem<>(p);
                item.setExpanded(true);
                if (folders(item, p, depth + 1)) { parent.getChildren().add(item); any = true; }
            }
        }
        return any;
    }

    private boolean walk(TreeItem<Path> parent, Path dir, int depth) {
        var any = false;
        for (var e : FileTreeItem.entries(dir)) {
            var p = e.path();
            if (count >= MAX) break;
            if (e.dir()) {
                if (depth >= DEPTH) continue;
                var item = new TreeItem<>(p);
                item.setExpanded(true);
                var inside = walk(item, p, depth + 1);
                var named = !f.onFiles() && regex && name.test(p.getFileName().toString());
                if (inside || named || f.foldersOnly() && !regex) { parent.getChildren().add(item); any = true; count++; }
            } else if (f.fileMatches(p, open, now) && (!regex || name.test(p.getFileName().toString()))) {
                parent.getChildren().add(new TreeItem<>(p));
                count++;
                any = true;
            }
        }
        return any;
    }

}
