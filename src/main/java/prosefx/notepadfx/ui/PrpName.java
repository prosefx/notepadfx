package prosefx.notepadfx.ui;

import java.nio.file.Path;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A file of a PRP, read from its name: {@code 001300-name.md} is the PRP itself (slot 00), {@code 001301.status.jsonl} and
 * {@code 001302-notes.md} are its own files (slot 01, 02). Only files inside a {@code prp} folder count, so a README is never taken for one.
 * The older {@code 07-prp-name.md} / {@code 07-prp.status.md} names are read too.
 */
record PrpName(String number, String slot, String text, boolean closed) {
    static final Pattern NEW = Pattern.compile("^([0-9A-Z]{4})([0-9A-Z]{2})(?:-(.+?)|\\.(.+?))(\\.closed)?\\.[A-Za-z0-9]+$");
    static final Pattern OLD = Pattern.compile("^(\\d{2,3})-prp([.-])(.+?)(\\.closed)?\\.(md|txt)$");
    static final String MAIN = "00";

    static Optional<PrpName> of(Path file) {
        var dir = file.getParent();
        if (dir == null || dir.getFileName() == null || !dir.getFileName().toString().equals("prp")) return Optional.empty();
        var name = file.getFileName().toString();
        var n = NEW.matcher(name);
        if (n.matches()) {
            var text = (n.group(3) != null ? n.group(3) : n.group(4)).replace('_', ' ');
            return Optional.of(new PrpName(n.group(1), n.group(2), text, n.group(5) != null));
        }
        var o = OLD.matcher(name);
        if (o.matches()) return Optional.of(new PrpName(o.group(1), o.group(2).equals("-") ? MAIN : "..", o.group(3).replace('_', ' '), o.group(4) != null));
        return Optional.empty();
    }

    boolean main() { return slot.equals(MAIN); }

    /** What the badge says: the number without its leading zeros but two symbols at least (0A, 13), and for a PRP's own file the slot after a dot. */
    String shown() { return trimmed(number); }

    String badge() { return main() ? shown() : shown() + "·" + (slot.equals("..") ? "" : slot); }

    String title() { return text + (closed ? " (closed)" : ""); }

    static String trimmed(String n) { return n.length() <= 2 ? n : n.replaceFirst("^0+(?=..)", ""); }
}
