package prosefx.notepadfx.ui;

import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.function.Predicate;

/**
 * The buttons above the Files tree, with the regex box: which folders and files the tree shows. Every switch that is on must hold (all of them are
 * "and"): git repositories only, proj projects only (a proj.json or a prp folder), what notepadfx can edit, what is open now, what changed in the
 * last week, folders only.
 */
record FileFilter(boolean repos, boolean projects, boolean editable, boolean open, boolean recent, boolean foldersOnly) {
    static final FileFilter NONE = new FileFilter(false, false, false, false, false, false);
    static final Duration WEEK = Duration.ofDays(7);
    static final Set<String> TEXT = Set.of("md", "markdown", "txt", "text", "json", "jsonl", "xml", "html", "htm", "xhtml", "css", "js", "mjs", "ts", "tsx", "jsx",
        "java", "kt", "kts", "groovy", "gradle", "py", "rb", "go", "rs", "c", "h", "cpp", "hpp", "cs", "sh", "bash", "bat", "cmd", "ps1", "sql",
        "yaml", "yml", "toml", "ini", "cfg", "conf", "properties", "csv", "tsv", "log", "edn", "tex", "rst", "adoc", "svg", "gitignore", "env", "iml", "pom");
    static final Set<String> PLAIN_NAMES = Set.of("readme", "license", "makefile", "dockerfile", "notice", "changelog", "authors");

    boolean any() { return repos || projects || editable || open || recent || foldersOnly; }

    /** Some filter on the files themselves (the folder filters repos and projects only choose which folders are shown). */
    boolean onFiles() { return editable || open || recent || foldersOnly; }

    boolean onFolders() { return repos || projects; }

    static boolean isRepo(Path dir) { return Files.exists(dir.resolve(".git")); }

    static boolean isProject(Path dir) { return Files.isRegularFile(dir.resolve("prp").resolve("proj.json")) || Files.isDirectory(dir.resolve("prp")); }

    static boolean isEditable(Path file) {
        var n = file.getFileName().toString().toLowerCase(Locale.ROOT);
        var dot = n.lastIndexOf('.');
        return dot < 0 ? PLAIN_NAMES.contains(n) : TEXT.contains(n.substring(dot + 1));
    }

    /** A folder that is what the folder switches ask for (with none on, every folder is). */
    boolean folderMatches(Path dir) { return (!repos || isRepo(dir)) && (!projects || isProject(dir)); }

    boolean fileMatches(Path file, Set<Path> openFiles, Instant now) {
        if (foldersOnly) return false;
        if (editable && !isEditable(file)) return false;
        if (open && !openFiles.contains(file.toAbsolutePath().normalize())) return false;
        if (recent) {
            try { if (Files.getLastModifiedTime(file).toInstant().isBefore(now.minus(WEEK))) return false; } catch (Exception e) { return false; }
        }
        return true;
    }

    Predicate<Path> nothing() { return p -> false; }
}
