package prosefx.notepadfx.state;

import datapotter.datahelper.Data;
import datapotter.datahelper.json.Json_I;
import java.util.*;

@Data
public final class Session extends Session_A implements Json_I<Session> {
    List<WorkspaceState> workspaces = new ArrayList<>();
    List<WindowState> windows = new ArrayList<>();
    String theme = "dark";
    Double zoom = 1.0;
    Boolean lineNumbers = false;
    Map<String, Integer> carets = new LinkedHashMap<>();
    Map<String, Double> zooms = new LinkedHashMap<>();
    Map<String, FoldState> folds = new LinkedHashMap<>();
    /** The outline under the open files, in one column with them, instead of its own column on the right: more width for the text. */
    Boolean outlineBelow = true;
    /** 1 once the layout has been chosen the way it is now: the outline under the open files (an older session file is moved over once). */
    Integer layoutVersion;
    Boolean outlineBullets = true;
    Boolean outlineParagraphs = true;
    List<String> outlineShow = new ArrayList<>(List.of("h1", "h2", "h3", "h4", "h5", "h6", "para", "b1", "b2", "b3"));
    String outlineFilter = "";
    List<String> recent = new ArrayList<>();
    String externalEditor = "code.exe";
    String journalFolder = "";
    String journalFile = "yyyy_MM_dd.md";
}
