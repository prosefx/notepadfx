package prosefx.notepadfx.ui;

import prosefx.notepadfx.sys.Journal;
import java.nio.file.Path;
import java.util.*;
import java.util.function.*;

/**
 * The lines of the tab list, worked out from the open files alone (no JavaFX): files grouped by project; inside a group the PRPs
 * by number ascending, each followed by its own files, then the files that are not PRP files in the order they were opened.
 */
final class TabRows {
    record Built(List<TabRow> rows, List<String> groups) {}

    /**
     * @param order    the groups in the order the user left them; a group not in it comes after, in the order it first appeared; "no project" is last
     * @param folded   groups shown as their header only
     * @param shown    the filter: a file it refuses is left out, and so is a group left empty
     * @param parentOf the file of a PRP that is not open, found next to its own file; empty when it is not on disk
     */
    static Built build(List<Path> docs, List<String> order, Set<String> folded, Predicate<Path> shown,
                       Function<Path, ProjectInfo> projectOf, Function<Path, Optional<Path>> parentOf) {
        var byGroup = new LinkedHashMap<String, List<Path>>();
        var info = new HashMap<String, ProjectInfo>();
        for (var p : docs) {
            if (!shown.test(p)) continue;
            var project = projectOf.apply(p);
            info.putIfAbsent(project.key(), project);
            byGroup.computeIfAbsent(project.key(), k -> new ArrayList<>()).add(p);
        }
        var groups = new ArrayList<>(byGroup.keySet());
        var appeared = new HashMap<String, Integer>();
        groups.forEach(k -> appeared.put(k, appeared.size()));
        groups.sort(Comparator.comparingInt((String k) -> k.isEmpty() ? 2 : order.contains(k) ? 0 : 1)
            .thenComparingInt(k -> order.contains(k) ? order.indexOf(k) : appeared.get(k)));
        var rows = new ArrayList<TabRow>();
        for (var key : groups) {
            var files = byGroup.get(key);
            var isFolded = folded.contains(key);
            rows.add(new TabRow.Header(key, info.get(key), files.size(), isFolded));
            if (!isFolded) inGroup(key, files, parentOf, rows);
        }
        return new Built(rows, groups);
    }

    private static void inGroup(String key, List<Path> files, Function<Path, Optional<Path>> parentOf, List<TabRow> rows) {
        var byNumber = new TreeMap<String, List<Path>>();
        var plain = new ArrayList<Path>();
        for (var p : files) {
            var prp = PrpName.of(p);
            if (prp.isPresent()) byNumber.computeIfAbsent(prp.get().number(), k -> new ArrayList<>()).add(p); else plain.add(p);
        }
        plain.sort((Comparator<Path>) TabRows::within);
        for (var entry : byNumber.entrySet()) {
            var all = entry.getValue();
            var mains = all.stream().filter(p -> PrpName.of(p).get().main()).sorted().toList();
            var subs = all.stream().filter(p -> !PrpName.of(p).get().main())
                .sorted(Comparator.comparing((Path p) -> PrpName.of(p).get().slot()).thenComparing(p -> p)).toList();
            for (var m : mains) rows.add(new TabRow.Tab(key, m, PrpName.of(m).get(), false));
            var hangs = !mains.isEmpty();
            if (!hangs && !subs.isEmpty()) {
                var parent = parentOf.apply(subs.getFirst());
                if (parent.isPresent()) { rows.add(new TabRow.Ghost(key, parent.get(), PrpName.of(parent.get()).get())); hangs = true; }
            }
            for (var s : subs) rows.add(new TabRow.Tab(key, s, PrpName.of(s).get(), hangs));
        }
        for (var p : plain) rows.add(new TabRow.Tab(key, p, null, false));
    }

    /** Scratch tabs first by number, then dated journal files newest first, then everything else as opened. */
    static int rank(Path p) { return ScratchFiles.number(p).isPresent() ? 0 : Journal.dayOf(Journal.PATTERN, p).isPresent() ? 1 : 2; }

    static int within(Path a, Path b) {
        var ra = rank(a);
        if (ra != rank(b)) return Integer.compare(ra, rank(b));
        return ra == 0 ? Integer.compare(ScratchFiles.number(a).getAsInt(), ScratchFiles.number(b).getAsInt())
            : ra == 1 ? b.getFileName().toString().compareTo(a.getFileName().toString()) : 0;
    }

    /** The open files in the order the list shows them (folded groups included). */
    static List<Path> order(List<Path> docs, List<String> order, Function<Path, ProjectInfo> projectOf) {
        return build(docs, order, Set.of(), p -> true, projectOf, p -> Optional.empty()).rows().stream()
            .filter(r -> r instanceof TabRow.Tab).map(r -> ((TabRow.Tab) r).path()).toList();
    }

    private TabRows() {}
}
