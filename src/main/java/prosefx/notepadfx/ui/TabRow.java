package prosefx.notepadfx.ui;

import java.nio.file.Path;

/** A line of the tab list: a project's header, an open file, or the not-open PRP that an open file of it hangs from. */
sealed interface TabRow {
    String group();

    record Header(String group, ProjectInfo project, int count, boolean folded) implements TabRow {}

    /** An open file. {@code child}: it is a PRP's own file shown under that PRP. {@code prp} is null for a file that is not a PRP file. */
    record Tab(String group, Path path, PrpName prp, boolean child) implements TabRow {}

    /** A PRP that is not open, shown (dimmed) because one of its own files is; clicking it opens {@code file}. */
    record Ghost(String group, Path file, PrpName prp) implements TabRow {}
}
