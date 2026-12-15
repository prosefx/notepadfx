package prosefx.notepadfx.doc;

import java.nio.file.*;
import javafx.beans.property.*;
import prosefx.notepadfx.editor.*;

public final class Doc {
    /** Where the file is. It changes only when the file is renamed or moved in the app (Docs.moved). */
    public Path path;
    public final BooleanProperty dirty = new SimpleBooleanProperty();
    public final IntegerProperty version = new SimpleIntegerProperty();
    /** Completes when the document is closed (tab or window), for `--wait` callers such as an editor hook. */
    public final java.util.concurrent.CompletableFuture<Void> closed = new java.util.concurrent.CompletableFuture<>();
    final BooleanProperty differsFromFile = new SimpleBooleanProperty();
    Editor editor;
    FileText loaded;
    boolean source;
    boolean shownOnce;
    /** The editor now showing this document: it changes when Ctrl+E swaps the formatted view and the source view. */
    final ReadOnlyObjectWrapper<Editor> editorShown = new ReadOnlyObjectWrapper<>();
    /** The editor the window last set up (line numbers, links, fold tracking). */
    Editor setUp;

    Doc(Path path) { this.path = path; }

    public String name() { return path.getFileName().toString(); }

    public boolean markdown() {
        var n = name().toLowerCase();
        return n.endsWith(".md") || n.endsWith(".markdown");
    }

    public boolean source() { return source; }

    /** True the first time it is asked: the file is shown for the first time (its caret and folds are restored then). */
    public boolean firstShow() { var first = !shownOnce; shownOnce = true; return first; }

    /** True once for each new editor (the first, and each one Ctrl+E makes): it needs the window's set-up. */
    public boolean editorNeedsSetUp() { var e = editor(); var fresh = setUp != e; setUp = e; return fresh; }

    public ReadOnlyObjectProperty<Editor> editorProperty() { return editorShown.getReadOnlyProperty(); }

    public String text() { return editor != null ? editor.text() : file().text(); }

    public boolean hasEditor() { return editor != null; }

    /** Who opened this file from the command line (`--owner`), or null when a person opened it. Only the owner may close it without being asked about it. */
    String owner;

    public String owner() { return owner; }

    public void owner(String name) { owner = name; }

    public String encoding() {
        var f = file();
        return "UTF-8" + (Boolean.TRUE.equals(f.bom()) ? " BOM" : "") + (Boolean.TRUE.equals(f.crlf()) ? "  CRLF" : "  LF");
    }

    public Editor editor() {
        if (editor == null) attach(markdown() && !source ? new ProseEditor() : new TextEditor(), file().text());
        return editor;
    }

    void attach(Editor e, String text) {
        editor = e;
        editor.baseDirectory(path.getParent());
        editor.load(text);
        differsFromFile.set(!text.equals(file().text()));
        dirty.unbind();
        dirty.bind(editor.dirty().or(differsFromFile));
        editor.onChange(() -> version.set(version.get() + 1));
        editorShown.set(e); // last, so whoever follows it meets a loaded editor
    }

    public boolean toggleSource() {
        if (!markdown()) return false;
        var old = editor();
        var text = old.text();
        var at = CaretMap.index(old.outline(), old.caret().getValue().intValue());
        old.close();
        source = !source;
        attach(source ? new TextEditor() : new ProseEditor(), text);
        CaretMap.restore(editor, at);
        version.set(version.get() + 1);
        return true;
    }

    /**
     * Why the file could not be read when it was opened, or null. Such a document shows a notice instead of an editor
     * and refuses to save, because whatever it holds is not the file's text and saving it would replace the file.
     */
    String unreadable;

    public String unreadable() { file(); return unreadable; }

    FileText file() {
        if (loaded == null) {
            try {
                loaded = FileText.read(path);
                unreadable = null;
            } catch (java.io.IOException e) {
                loaded = FileText.empty();
                unreadable = FileText.why(e);
            }
            stamp = stampOf(path);
        }
        return loaded;
    }

    public void save() throws Exception {
        if (unreadable != null) throw new java.io.IOException("not saved: " + name() + " could not be read (" + unreadable + "), so saving would replace the file with this text");
        var t = text();
        var bytes = file().encode(t);
        if (missing && path.getParent() != null) Files.createDirectories(path.getParent());
        if (channel != null) writeInPlace(channel, bytes);
        else try (var c = java.nio.channels.FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) { writeInPlace(c, bytes); }
        missing = false;
        stamp = stampOf(path);
        loaded.text(t);
        differsFromFile.set(false);
        if (editor != null) editor.markSaved();
    }

    // ---- the lock: while held, no other program can write to or delete the file; only this document can, through its own handle

    private java.nio.channels.FileChannel channel;
    private String lockedBy;
    private final BooleanProperty lockedProperty = new SimpleBooleanProperty();

    public boolean locked() { return channel != null; }

    public ReadOnlyBooleanProperty lockedProperty() { return lockedProperty; }

    /** Who set the lock: "person", or the name of the session that asked for it on the command line. Null when not locked. */
    public String lockedBy() { return lockedBy; }

    /**
     * Holds the file open so that every other program's attempt to write to it fails at once ("in use by another process"),
     * while reading stays free. The operating system lets go if notepadfx ends, however it ends. Windows only.
     */
    public void lock(String by) throws java.io.IOException {
        if (channel != null) return;
        try {
            channel = java.nio.channels.FileChannel.open(path, StandardOpenOption.READ, StandardOpenOption.WRITE,
                com.sun.nio.file.ExtendedOpenOption.NOSHARE_WRITE, com.sun.nio.file.ExtendedOpenOption.NOSHARE_DELETE);
        } catch (UnsupportedOperationException e) {
            throw new java.io.IOException("locking a file needs Windows");
        } catch (java.io.IOException e) {
            throw new java.io.IOException("could not lock " + name() + ": another program has it open for writing (" + e.getMessage() + ")");
        }
        lockedBy = by;
        lockedProperty.set(true);
    }

    public void unlock() {
        if (channel == null) return;
        try { channel.close(); } catch (java.io.IOException e) { System.err.println("notepadfx: " + e); }
        channel = null;
        lockedBy = null;
        lockedProperty.set(false);
    }

    /**
     * The new bytes go in over the old ones before the file is cut to their length, so a reader (a sync client, another
     * editor) never meets an empty file, which truncating first and then writing allowed. Written in place, not as a new
     * file moved over the old one: the file keeps its identity, which a synced drive tracks, and a program that has it
     * open does not block the save.
     */
    static void writeInPlace(java.nio.channels.FileChannel c, byte[] bytes) throws java.io.IOException {
        var b = java.nio.ByteBuffer.wrap(bytes);
        c.position(0);
        while (b.hasRemaining()) c.write(b);
        c.truncate(bytes.length);
        c.force(true);
    }

    // ---- the file changed under us (another editor, a script, another tool)

    /** What was found when the file on disk was compared with what this document last read or wrote. */
    public enum Disk { SAME, RELOADED, CONFLICT, DELETED }

    /** True once the file was found gone from disk while open: the text here is kept, and saving writes the file again. */
    boolean missing;

    public boolean missing() { return missing; }

    long stamp = -1;
    FileText pending;

    static long stampOf(Path p) {
        try { return Files.getLastModifiedTime(p).toMillis() * 31 + Files.size(p); } catch (java.io.IOException e) { return -1; }
    }

    /**
     * Compares the file with what was last read or written. Unchanged: SAME. Changed and nothing unsaved here: the new
     * text is loaded with the caret kept (RELOADED). Changed while there are unsaved edits: CONFLICT, and the disk text
     * waits for takeDisk() or keepMine().
     */
    public Disk syncFromDisk() {
        var s = stampOf(path);
        if (s != -1 && s == stamp) missing = false; // back as it was (a synced drive answers "gone" for a moment): the old flag must not outlive that
        if (loaded == null || unreadable != null || s == stamp) return Disk.SAME;
        if (s == -1) {
            if (missing || Files.exists(path)) return Disk.SAME; // already told, or there but not readable just now
            missing = true;
            return Disk.DELETED;
        }
        missing = false;
        FileText disk;
        try {
            disk = FileText.read(path);
        } catch (java.io.IOException e) {
            return Disk.SAME; // held by another program for a moment, say: keep what is here, and the stamp, so the next check tries again
        }
        stamp = s;
        if (disk.text().equals(loaded.text())) { loaded = disk; return Disk.SAME; }
        if (editor != null && dirty.get()) { pending = disk; return Disk.CONFLICT; }
        loaded = disk;
        replaceKeepingPlace();
        return Disk.RELOADED;
    }

    /**
     * A fresh look at the disk just before a save, because the watcher's flags can be stale (a synced drive reports a file
     * gone for a moment). True when the editor text may simply be written: the file holds what was last read here, or the
     * editor's own text, or is really gone. False for a real disagreement: the disk text is another one, whether the watcher
     * had already told of it or not, and it waits in diskText(). Thrown when the file changed but cannot be read now.
     */
    public boolean writableNow() throws java.io.IOException {
        if (loaded == null) return true;
        for (var tries = 0; tries < 3; tries++) {
            if (tries > 0) pause();
            var s = stampOf(path);
            if (s == -1 && Files.exists(path)) continue; // there but not readable just now
            missing = s == -1;
            if (missing) { pending = null; return true; }
            if (s == stamp && pending == null) return true;
            try {
                var disk = s == stamp ? pending : FileText.read(path);
                var same = disk.text().equals(loaded.text()) || disk.text().equals(text());
                stamp = s;
                pending = same ? null : disk;
                if (same) loaded = disk;
                return same;
            } catch (java.io.IOException e) { /* held by another program for a moment: look again */ }
        }
        throw new java.io.IOException(name() + " changed on disk and cannot be read just now, so nothing was written. Save again in a moment.");
    }

    private static void pause() { try { Thread.sleep(150); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    /** The text on disk that disagrees with the editor (after writableNow() returned false), or null. */
    public String diskText() { return pending == null ? null : pending.text(); }

    /** True while the file on disk holds text this document has not taken (see CONFLICT). */
    public boolean conflict() { return pending != null; }

    /** Resolves a CONFLICT by dropping the unsaved edits for the text on disk. */
    public void takeDisk() throws java.io.IOException {
        loaded = pending != null ? pending : FileText.read(path);
        pending = null;
        stamp = stampOf(path);
        replaceKeepingPlace();
    }

    /** Resolves a CONFLICT the other way: the edits stay, the document is still unsaved, and saving overwrites the disk text. */
    public void keepMine() {
        if (pending != null) loaded = pending;
        pending = null;
        differsFromFile.set(editor != null && !editor.text().equals(loaded.text()));
    }

    void replaceKeepingPlace() {
        differsFromFile.set(false);
        if (editor != null) {
            var at = editor.position();
            editor.load(loaded.text());
            editor.position(at);
        }
        version.set(version.get() + 1);
    }

    /** Reads the file again. When it cannot be read, nothing here changes and the reason is thrown; a document that could not be read when opened becomes a normal one once it can. */
    public void reload() throws java.io.IOException {
        loaded = FileText.read(path);
        unreadable = null;
        stamp = stampOf(path);
        differsFromFile.set(false);
        if (editor != null) editor.load(loaded.text());
        version.set(version.get() + 1);
    }
}
