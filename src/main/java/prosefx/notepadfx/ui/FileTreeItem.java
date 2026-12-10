package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.*;
import javafx.collections.ObservableList;
import javafx.scene.control.TreeItem;

final class FileTreeItem extends TreeItem<Path> {
    static final Set<String> SKIP = Set.of(".git", "target", "node_modules", ".idea", ".gradle", "build", "out", ".claude");
    static final int MAX = 4000, DEPTH = 10;
    boolean loaded;
    final boolean leaf;

    FileTreeItem(Path p) { this(p, Files.isDirectory(p)); }

    FileTreeItem(Path p, boolean dir) {
        super(p);
        leaf = !dir;
    }

    @Override public boolean isLeaf() { return leaf; }

    @Override
    public ObservableList<TreeItem<Path>> getChildren() {
        if (!loaded) {
            loaded = true;
            if (Slow.is(getValue())) loadSlow();
            else super.getChildren().setAll(entries(getValue()).stream().map(e -> new FileTreeItem(e.path(), e.dir())).toList());
        }
        return super.getChildren();
    }

    /** A slow folder: what was known last time at once (or a "reading" line), then the real listing replaces it when it arrives. */
    private void loadSlow() {
        var dir = getValue();
        var known = DirCache.get(dir);
        if (known != null) super.getChildren().setAll(items(known));
        else super.getChildren().setAll(new TreeItem<>(dir.resolve("reading...")));
        Thread.ofVirtual().start(() -> {
            var fresh = Dirs.sorted(Dirs.list(dir).stream().filter(e -> !SKIP.contains(e.name())).toList());
            var changed = DirCache.put(dir, fresh);
            if (changed || known == null) javafx.application.Platform.runLater(() -> merge(fresh));
        });
    }

    private static List<TreeItem<Path>> items(List<Dirs.Entry> entries) {
        return Dirs.sorted(entries.stream().filter(e -> !SKIP.contains(e.name())).toList()).stream().<TreeItem<Path>>map(e -> new FileTreeItem(e.path(), e.dir())).toList();
    }

    /** The fresh listing, keeping the children that are still there (and so what the person had opened below them). */
    private void merge(List<Dirs.Entry> fresh) {
        var keep = new HashMap<Path, TreeItem<Path>>();
        for (var c : super.getChildren()) keep.put(c.getValue(), c);
        var out = new ArrayList<TreeItem<Path>>();
        for (var e : fresh) out.add(keep.getOrDefault(e.path(), new FileTreeItem(e.path(), e.dir())));
        super.getChildren().setAll(out);
    }

    static List<Dirs.Entry> entries(Path dir) {
        return Dirs.sorted(Dirs.list(dir).stream().filter(e -> !SKIP.contains(e.name())).toList());
    }

    static List<Path> list(Path dir) { return entries(dir).stream().map(Dirs.Entry::path).toList(); }
}
