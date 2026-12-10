package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class WorkspaceCatalogTest {
    static Path dir(Path root, String p) throws Exception { return Files.createDirectories(root.resolve(p)); }

    @Test void bandsAreCodingOfficeJournalsAndSortedByName(@TempDir Path t) throws Exception {
        var code = dir(t, "code");
        var archive = dir(t, "code-archive");
        var docs = dir(t, "Documents");
        var notes = t.resolve("notes");
        var in = new WorkspaceCatalog.Inputs(List.of(), List.of(code, archive), List.of(docs), List.of(), null, notes, null);
        var out = WorkspaceCatalog.of(in);
        assertEquals(List.of("code", "code-archive", "Documents", "Notepadfx Temp"), out.stream().map(WorkspaceCatalog.Ws::name).toList());
        assertEquals(List.of(WorkspaceCatalog.Kind.CODING, WorkspaceCatalog.Kind.CODING, WorkspaceCatalog.Kind.OFFICE, WorkspaceCatalog.Kind.JOURNAL),
            out.stream().map(WorkspaceCatalog.Ws::kind).toList());
    }

    @Test void openFilesCountAndAnUnlistedFolderBecomesAWorkspace(@TempDir Path t) throws Exception {
        var code = dir(t, "code");
        var org = dir(t, "code/acme/billing/prp");
        Files.writeString(org.resolve("proj.json"), "{\"name\":\"billing\"}");
        var f1 = Files.writeString(org.resolve("000100-x.md"), "");
        var other = dir(t, "elsewhere/thing/.git");
        var f2 = Files.writeString(other.getParent().resolve("a.md"), "");
        var in = new WorkspaceCatalog.Inputs(List.of(), List.of(code), List.of(), List.of(f1, f2), null, t.resolve("notes"), null);
        var out = WorkspaceCatalog.of(in);
        var c = out.stream().filter(w -> w.name().equals("code")).findFirst().get();
        assertEquals(1, c.open());
        var e = out.stream().filter(w -> w.name().equals("elsewhere")).findFirst().get();
        assertEquals(WorkspaceCatalog.Kind.CODING, e.kind());
        assertEquals(1, e.open());
    }

    @Test void wsinfoJsonOverridesNameAndKind(@TempDir Path t) throws Exception {
        var d = dir(t, "mine");
        Files.writeString(d.resolve("wsinfo.json"), "{\"uuid\":\"u\",\"name\":\"My Notes\",\"kind\":\"journal\",\"style\":\"obsidian\"}");
        var out = WorkspaceCatalog.of(new WorkspaceCatalog.Inputs(List.of(d), List.of(), List.of(), List.of(), null, t.resolve("notes"), null));
        var w = out.stream().filter(x -> x.name().equals("My Notes")).findFirst().get();
        assertEquals(WorkspaceCatalog.Kind.JOURNAL, w.kind());
        assertEquals("obsidian", w.style());
    }

    @Test void aLogseqGraphIsFoundFromAnOpenFile(@TempDir Path t) throws Exception {
        var graph = dir(t, "lq");
        Files.createDirectories(graph.resolve("logseq"));
        Files.writeString(graph.resolve("logseq/config.edn"), "{}");
        var f = Files.writeString(dir(t, "lq/journals").resolve("2026_11_05.md"), "");
        var out = WorkspaceCatalog.of(new WorkspaceCatalog.Inputs(List.of(), List.of(), List.of(), List.of(f), null, t.resolve("notes"), null));
        var w = out.stream().filter(x -> x.name().equals("lq")).findFirst().get();
        assertEquals(WorkspaceCatalog.Kind.JOURNAL, w.kind());
        assertEquals("logseq", w.style());
        var projects = WorkspaceCatalog.projects(w, List.of(f), null);
        assertEquals(List.of("Daily"), projects.stream().map(WorkspaceCatalog.Proj::label).toList());
        assertEquals(1, projects.get(0).open());
    }

    @Test void theHomeFolderIsACodingWorkspaceAndTheInnerWorkspacesWin(@TempDir Path t) throws Exception {
        var home = dir(t, "home");
        var notes = dir(t, "home/prosefx/journals");
        var graph = dir(t, "home/graph");
        Files.createDirectories(graph.resolve("logseq"));
        Files.writeString(graph.resolve("logseq/config.edn"), "{}");
        var chats = Files.writeString(dir(t, "home/data/app").resolve("a.md"), "");
        var note = Files.writeString(dir(t, "home/prosefx/journals/pages").resolve("scratch___1.md"), "");
        var page = Files.writeString(dir(t, "home/graph/journals").resolve("2026_11_05.md"), "");
        var out = WorkspaceCatalog.of(new WorkspaceCatalog.Inputs(List.of(), List.of(), List.of(), List.of(chats, note, page), null, notes, home));
        var byName = new HashMap<String, WorkspaceCatalog.Ws>();
        out.forEach(w -> byName.put(w.name(), w));
        assertEquals(WorkspaceCatalog.Kind.CODING, byName.get("home").kind());
        assertEquals(1, byName.get("home").open());
        assertEquals(1, byName.get("Notepadfx Temp").open());
        assertEquals(1, byName.get("graph").open());
        var projects = WorkspaceCatalog.projects(byName.get("home"), List.of(chats), null);
        assertTrue(projects.stream().anyMatch(p -> p.label().equals("data") && p.open() == 1));
        assertTrue(projects.stream().noneMatch(p -> p.label().startsWith(".")));
    }

    @Test void theIconObjectOfWsinfoNamesAFileBesideIt(@TempDir Path t) throws Exception {
        var d = dir(t, "mine");
        Files.write(d.resolve("wsinfo-icon.png"), new byte[]{1});
        Files.writeString(d.resolve("wsinfo.json"), "{\"uuid\":\"u1\",\"name\":\"Mine\",\"icon\":{\"relpath\":\"wsinfo-icon.png\"},\"kind\":\"office\"}");
        var w = WorkspaceCatalog.of(new WorkspaceCatalog.Inputs(List.of(d), List.of(), List.of(), List.of(), null, t.resolve("notes"), null)).stream().filter(x -> x.name().equals("Mine")).findFirst().get();
        assertEquals(d.resolve("wsinfo-icon.png"), w.iconFile());
        assertEquals("u1", w.uuid());
        Files.writeString(d.resolve("wsinfo.json"), "{\"uuid\":\"u1\",\"name\":\"Mine\",\"icon\":{\"relpath\":\"gone.png\"},\"kind\":\"office\"}");
        var w2 = WorkspaceCatalog.of(new WorkspaceCatalog.Inputs(List.of(d), List.of(), List.of(), List.of(), null, t.resolve("notes"), null)).stream().filter(x -> x.name().equals("Mine")).findFirst().get();
        assertNull(w2.iconFile(), "a path that is not a file is ignored");
    }

    @Test void aProjectsIconIsTheFileOfItsRelpathOrTheOldString(@TempDir Path t) throws Exception {
        var prp = dir(t, "p1/prp");
        Files.write(dir(t, "p1/brand").resolve("x.png"), new byte[]{1});
        Files.writeString(prp.resolve("proj.json"), "{\"uuid\":\"a\",\"name\":\"p1\",\"icon\":{\"relpath\":\"../brand/x.png\"}}");
        ProjectInfo.forget();
        assertEquals(t.resolve("p1/brand/x.png").normalize().toString(), ProjectInfo.at(t.resolve("p1")).icon());
        Files.writeString(prp.resolve("proj.json"), "{\"uuid\":\"a\",\"name\":\"p1\",\"icon\":\"brand/x.png\"}");
        assertEquals(t.resolve("p1/brand/x.png").normalize().toString(), ProjectInfo.at(t.resolve("p1")).icon());
        Files.writeString(prp.resolve("proj.json"), "{\"uuid\":\"a\",\"name\":\"p1\",\"icon\":{\"githubslug\":\"acme\"}}");
        assertNull(ProjectInfo.at(t.resolve("p1")).icon(), "proj fetches the others into its cache");
    }

    @Test void projSettingsAreReadFromItsToml(@TempDir Path t) throws Exception {
        var f = Files.writeString(t.resolve("Settings.toml"), "codebase.primary = ['C:\\user\\code']\ncodebase.mirror = ['C:\\user\\github-mirror']\ngroup.docs.paths = ['G:\\Shared drives\\Documents']\nother = 1\n");
        var s = ProjSettings.parse(f);
        assertEquals(2, s.coding().size());
        assertEquals(1, s.office().size());
        assertTrue(s.office().get(0).toString().endsWith("Documents"));
    }
}
