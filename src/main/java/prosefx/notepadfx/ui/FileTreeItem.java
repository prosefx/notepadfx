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

    FileTreeItem(Path p) {
        super(p);
        leaf = !Files.isDirectory(p);
    }

    @Override public boolean isLeaf() { return leaf; }

    @Override
    public ObservableList<TreeItem<Path>> getChildren() {
        if (!loaded) {
            loaded = true;
            super.getChildren().setAll(list(getValue()).stream().map(FileTreeItem::new).toList());
        }
        return super.getChildren();
    }

    static List<Path> list(Path dir) {
        try (var s = Files.list(dir)) {
            return s.filter(p -> !SKIP.contains(p.getFileName().toString()))
                .sorted(Comparator.comparing((Path p) -> !Files.isDirectory(p)).thenComparing(p -> p.getFileName().toString().toLowerCase()))
                .toList();
        } catch (Exception e) {
            return List.of();
        }
    }
}
