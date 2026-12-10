package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class TabRowsTest {
    static final Path LEDGER = Path.of("/w/ledger"), BILLING = Path.of("/w/billing");

    static ProjectInfo project(Path file) {
        var p = file.toString().replace('\\', '/');
        if (p.startsWith("/w/ledger")) return new ProjectInfo(LEDGER, "ledger", null, "u1");
        if (p.startsWith("/w/billing")) return new ProjectInfo(BILLING, "billing", null, "u2");
        return ProjectInfo.NONE;
    }

    static Path f(String project, String name) { return Path.of("/w", project, name); }

    static TabRows.Built build(List<Path> docs, List<String> order, Set<String> folded) {
        return TabRows.build(docs, order, folded, p -> true, TabRowsTest::project,
            p -> Optional.of(p.resolveSibling("001300-parent.md")));
    }

    static List<String> names(TabRows.Built b) {
        return b.rows().stream().map(r -> switch (r) {
            case TabRow.Header h -> "H:" + h.project().name() + ":" + h.count() + (h.folded() ? ":folded" : "");
            case TabRow.Tab t -> (t.child() ? "  " : "") + (t.prp() == null ? t.path().getFileName() : t.prp().badge());
            case TabRow.Ghost g -> "ghost:" + g.prp().shown();
        }).toList();
    }

    @Test void prpsAreSortedByNumberAndTheirOwnFilesHangUnderThem() {
        var b = build(List.of(f("ledger", "prp/001A00-b.md"), f("ledger", "prp/001302-notes.md"), f("ledger", "prp/001300-a.md"),
            f("ledger", "prp/001301.status.jsonl"), f("ledger", "CLAUDE.md"), f("ledger", "prp/000A00-old.closed.md")), List.of(), Set.of());
        assertEquals(List.of("H:ledger:6", "0A", "13", "  13·01", "  13·02", "1A", "CLAUDE.md"), names(b));
    }

    @Test void anOpenFileOfAPrpThatIsNotOpenHangsUnderADimmedParent() {
        var b = build(List.of(f("ledger", "prp/001301.status.jsonl")), List.of(), Set.of());
        assertEquals(List.of("H:ledger:1", "ghost:13", "  13·01"), names(b));
    }

    @Test void withoutAParentOnDiskTheFileStandsAloneWithItsFullBadge() {
        var b = TabRows.build(List.of(f("ledger", "prp/001301.status.jsonl")), List.of(), Set.of(), p -> true, TabRowsTest::project, p -> Optional.empty());
        assertEquals(List.of("H:ledger:1", "13·01"), names(b));
    }

    @Test void groupsFollowTheSavedOrderNewOnesComeAfterAndNoProjectIsLast() {
        var docs = List.of(f("ledger", "a.md"), Path.of("/x/loose.txt"), f("billing", "b.md"));
        assertEquals(List.of(LEDGER.toString(), BILLING.toString(), ""), build(docs, List.of(), Set.of()).groups());
        assertEquals(List.of(BILLING.toString(), LEDGER.toString(), ""), build(docs, List.of(BILLING.toString(), LEDGER.toString()), Set.of()).groups());
    }

    @Test void aFoldedGroupIsItsHeaderOnlyAndTheFilterDropsEmptyGroups() {
        var docs = List.of(f("ledger", "a.md"), f("billing", "b.md"));
        assertEquals(List.of("H:ledger:1:folded", "H:billing:1", "b.md"), names(build(docs, List.of(), Set.of(LEDGER.toString()))));
        var only = TabRows.build(docs, List.of(), Set.of(), p -> p.endsWith("b.md"), TabRowsTest::project, p -> Optional.empty());
        assertEquals(List.of("H:billing:1", "b.md"), names(only));
    }

    @Test void theDisplayOrderIncludesFoldedGroups() {
        var docs = List.of(f("ledger", "z.md"), f("billing", "b.md"), f("ledger", "prp/001300-a.md"));
        assertEquals(List.of(f("ledger", "prp/001300-a.md"), f("ledger", "z.md"), f("billing", "b.md")), TabRows.order(docs, List.of(), TabRowsTest::project));
    }

    @Test void manyGroupsSortWithoutTheComparatorReadingTheListItSorts() {
        var docs = new ArrayList<Path>();
        for (var i = 0; i < 80; i++) docs.add(Path.of("/w/p" + i + "/a.md"));
        var b = TabRows.build(docs, List.of(), Set.of(), p -> true, p -> new ProjectInfo(p.getParent(), "p", null, null), p -> Optional.empty());
        assertEquals(80, b.groups().size());
        assertEquals(docs.getFirst().getParent().toString(), b.groups().getFirst());
    }

    @Test void prpNamesOldAndNewAndOnlyInsideAPrpFolder() {
        assertEquals("13", PrpName.of(f("l", "prp/001300-x_y.md")).get().badge());
        assertEquals("x y", PrpName.of(f("l", "prp/001300-x_y.md")).get().text());
        assertEquals("13·01", PrpName.of(f("l", "prp/001301.status.jsonl")).get().badge());
        assertEquals("status", PrpName.of(f("l", "prp/001301.status.jsonl")).get().text());
        assertEquals("13·ZZ", PrpName.of(f("l", "prp/0013ZZ-01.logs.md")).get().badge());
        assertTrue(PrpName.of(f("l", "prp/001100-x.closed.md")).get().closed());
        assertEquals("07", PrpName.of(f("l", "prp/07-prp-old.md")).get().badge());
        assertTrue(PrpName.of(f("l", "prp/07-prp.status.md")).get().slot().equals(".."));
        assertTrue(PrpName.of(f("l", "DESIGN-notes.md")).isEmpty());
        assertTrue(PrpName.of(f("l", "prp/README.md")).isEmpty());
    }

    @Test void theProjectIsFoundFromTheNearestProjJson(@TempDir Path tmp) throws Exception {
        var proj = Files.createDirectories(tmp.resolve("ledger/prp"));
        Files.writeString(proj.resolve("proj.json"), "{ \"uuid\": \"abc\", \"name\": \"ledger\", \"icon\": \"https://x/i.png\" }");
        var sub = Files.createDirectories(tmp.resolve("ledger/app/src"));
        ProjectInfo.forget();
        var p = ProjectInfo.of(sub.resolve("A.java"));
        assertEquals("ledger", p.name());
        assertNull(p.icon(), "an address is fetched by proj into its cache, not read here");
        assertEquals(tmp.resolve("ledger").toAbsolutePath().normalize(), p.dir());
        assertEquals(p, ProjectInfo.of(proj.resolve("001300-x.md")));
        assertEquals("elsewhere", ProjectInfo.of(tmp.resolve("elsewhere/x.md")).name());
    }
}
