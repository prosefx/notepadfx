package prosefx.notepadfx.state;

import datapotter.datahelper.Data;
import datapotter.datahelper.json.Json_I;
import java.util.*;

@Data
public final class WindowState extends WindowState_A implements Json_I<WindowState> {
    Double x, y, width = 1280.0, height = 820.0;
    Boolean maximized = false;
    Boolean navVisible = true;
    Boolean tocVisible = true;
    Double navWidth = 300.0, tabsWidth = 210.0, tocWidth = 260.0;
    List<Double> navSplit = new ArrayList<>(List.of(0.32, 0.58));
    String workspace;
    String project;
    List<String> files = new ArrayList<>();
    String activeFile;
    List<String> groupOrder = new ArrayList<>();
    List<String> folded = new ArrayList<>();
    Double zoom;
    /** The person's own name for this window, and its colour (#rrggbb): null until one is given to it, "" when the person chose none. */
    String name, colour;
    /** The panes folded to their title: workspaces, projects, files, open, outline. */
    List<String> collapsed = new ArrayList<>();
    /** Filter buttons that are on in the Workspaces and Projects panes. */
    List<String> paneFilters = new ArrayList<>();
}
