package prosefx.notepadfx.editor;

import java.util.*;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.value.ObservableValue;
import javafx.scene.Node;
import prosefx.notepadfx.toc.OutlineNode;

public interface Editor {
    enum Copy { FORMATTED, HTML, MARKDOWN, PLAIN }

    Node node();

    Node toolbar();

    String text();

    void load(String text);

    void markSaved();

    /** Makes the text this, as one undo step, changing only what differs and keeping the caret and selection where they were. For a change made by an AI session through the command line. */
    void replaceText(String text);

    /** Selects lines from..to (from 1, inclusive, in the text as saved) and brings them into view; false when the text has no line from. */
    boolean selectLines(int from, int to);

    ReadOnlyBooleanProperty dirty();

    void onChange(Runnable listener);

    List<OutlineNode> outline();

    ObservableValue<Number> caret();

    int position();

    void position(int pos);

    void goTo(int anchor);

    String where();

    /** The text words and characters are counted in: what the reader sees, not the Markdown around it. */
    default String countedText() { return text(); }

    void cut();

    void copy();

    void paste(boolean plain);

    void copyAll(Copy format);

    void zoom(double zoom);

    ObservableValue<Number> zoomChanges();

    boolean lineNumbersSupported();

    void lineNumbers(boolean on);

    Set<String> folded();

    void folded(Collection<String> keys);

    ObservableValue<?> foldChanges();

    void collapseAll();

    void expandAll();

    void theme(boolean dark);

    void focus();

    /** Dictation, read aloud and their stop; false where the editor has none (plain text). */
    default boolean dictate() { return false; }

    default boolean read() { return false; }

    /** Spelling and grammar: on at the first call, then the next issue. False when this editor has none. */
    default boolean nextIssue() { return false; }

    default boolean stopSpeech() { return false; }

    /** After a dictation: go through the suggested changes (Down, Up, Enter accepts, Delete rejects, Esc leaves), or out of them; false where there are none. */
    default boolean review() { return false; }

    /** A panel to show beside the editor (the suggested changes), or null. It hides itself when it has nothing to show. */
    default Node side() { return null; }

    /** Next (direction > 0) or previous comment (a paragraph or line starting `>>`), wrapping around; false when there is none. */
    default boolean comment(int direction) { return false; }

    /** The folder that relative pictures in the text are read against. Called before load. */
    default void baseDirectory(java.nio.file.Path dir) {}

    /** What to do with an address followed in the text (Ctrl+click, Ctrl+Enter). Called once when the editor is first shown. */
    default void links(java.util.function.Consumer<String> handler) {}

    default void close() {}
}
