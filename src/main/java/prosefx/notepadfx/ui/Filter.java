package prosefx.notepadfx.ui;

import java.util.function.Predicate;
import java.util.regex.*;
import javafx.scene.control.TextField;

/**
 * What a filter box means, the same in every pane (open files, projects, files, outline): its text as a regular
 * expression, case ignored; text that is not a valid expression is looked for as plain text, and the box turns red to say
 * so. Each pane had its own copy before and they had drifted apart (one showed everything, one did not turn red).
 */
record Filter(Pattern pattern, boolean bad) {

    static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    static Filter of(String text) {
        if (text == null || text.isBlank()) return new Filter(null, false);
        try {
            return new Filter(Pattern.compile(text.strip(), FLAGS), false);
        } catch (PatternSyntaxException e) {
            return new Filter(Pattern.compile(Pattern.quote(text.strip()), FLAGS), true);
        }
    }

    /** The filter of this box, with the box marked red when its text is not a valid expression. */
    static Filter of(TextField box) {
        var f = of(box.getText());
        box.getStyleClass().remove("np-bad");
        if (f.bad) box.getStyleClass().add("np-bad");
        return f;
    }

    Predicate<String> test() { return pattern == null ? s -> true : s -> pattern.matcher(s).find(); }
}
