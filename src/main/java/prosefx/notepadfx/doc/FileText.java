package prosefx.notepadfx.doc;

import datapotter.datahelper.Data;
import java.nio.file.*;

import static java.nio.charset.StandardCharsets.UTF_8;

@Data
public final class FileText extends FileText_A {
    static final String BOM = "﻿";
    String text;
    Boolean crlf;
    Boolean bom;

    /** The file's text; a file that is not there reads as empty. Throws when it cannot be read: never returns a stand-in text, which a save would write over the file. */
    static FileText read(Path p) throws java.io.IOException {
        var raw = Files.exists(p) ? Files.readString(p, UTF_8) : "";
        var bom = raw.startsWith(BOM);
        if (bom) raw = raw.substring(1);
        return new FileText().text(raw.replace("\r\n", "\n")).crlf(raw.contains("\r\n")).bom(bom);
    }

    static FileText empty() { return new FileText().text("").crlf(false).bom(false); }

    /** Why a read failed, in words for the person. */
    static String why(java.io.IOException e) {
        return e instanceof java.nio.charset.CharacterCodingException ? "it is not UTF-8 text"
            : e instanceof java.nio.file.AccessDeniedException || e instanceof FileSystemException && String.valueOf(e.getMessage()).contains("used by another process") ? "another program has it open"
            : e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
    }

    byte[] encode(String t) {
        var s = crlf ? t.replace("\n", "\r\n") : t;
        return ((bom ? BOM : "") + s).getBytes(UTF_8);
    }
}
