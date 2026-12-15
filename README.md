# notepadfx

A fast markdown and text editor for the desktop, in JavaFX.

![notepadfx 0.1.2: workspaces, projects and files on the left, vertical tabs, the markdown editor with folding and line numbers, the outline on the right](docs/screenshots/notepadfx-0.1.2.png)

*Screenshot of notepadfx 0.1.2, taken 2026-10-26. When the app looks different from this, take a new one and name it after the version shown.*

- Workspaces in three bands (Coding Workspaces, Office Workspaces, Journals/Scratchpads), an Organization/Projects pane and a Files pane, each with a regex filter. Whatever is open is listed, with how many tabs, and the panes follow the file on screen. Workspaces are the folders you add, the code folders and groups known to [proj](https://github.com/littlejlib/proj), and your home folder; a `wsinfo.json` in a workspace folder can give it a name, an icon and a kind.
- Vertical tabs grouped by project (the nearest `prp/proj.json`, else the folder), the whole file name wrapped, a PRP shown by its number with its own files hanging under it, groups and tabs that can be dragged and folded, and a cross on a group that closes its tabs. Project icons come from proj's icon cache. The Files pane shows every file and folder, with buttons above the regex box that narrow it (git repositories, proj projects, what notepadfx can edit, open files, changed in the last week, folders only). A setting puts the outline under the open files, in one column, for more width.
- Files are made from the New file box: a numbered scratch tab (the Notepad habit; nothing to name until you save it with F2), today's journal, or a named file in a folder. The tab menu makes a file beside this one or in this PRP, renames it and changes its extension.
- An outline of the open file (headings, bullets and paragraphs) that wraps long entries and follows the caret.
- Every pane folds to its title (click the title or the arrow beside it) and unfolds to the height it had. The workspace, the project, the files tree and the list of open files all follow the file on screen, which glows in the list. Buttons in the Workspaces and Projects panes hide whatever has no file open, or show only git repositories, proj projects, or one kind of workspace.
- Each window has its own colour, on its taskbar icon and along its edges, and can be given a name, which then comes first in its title (Ctrl+Shift+L, or Settings).
- Saving never replaces a newer file unasked: when the text on disk is not the text that was opened, both are shown as a line diff, to keep one or the other.
- Several windows in one process. Launching notepadfx again opens a new window in the running process; a tab can be dragged out into its own window, or between windows.
- Keyboard first: every action is on a function key, and the legend along the bottom is clickable.
- Light and dark themes.
- Fenced code blocks (triple backticks) are code: typed text, Tab and indentation stay literal, and a block in a list item, indented with a tab or spaces, is saved byte for byte.
- YAML front matter at the top of a markdown file is shown as a compact property block (key and value per line) and edited as text; an untouched file is saved byte for byte.

Markdown files open in the prosefx editor (WYSIWYG, saved losslessly); other text files in a plain editor.

## Slow folders (Google Drive, network shares)

A workspace on a shared drive or a network share is marked slow, by its path (`Shared drives`, `My Drive`, `\\server\share`) or by `"slow": true` in its `wsinfo.json`. Its projects and its folder tree are drawn at once from what notepadfx saw last time (kept in `cache/dirs.tsv` in its own folder) and read again in the background; a changed folder is redrawn when the reading arrives. Folder listings are read with the kind of each entry taken from the listing itself, one call per folder instead of one per entry.

## Keys

F1 settings, F2 save, F3 dictate (start, pause, resume), F4 close tab, F5 refresh, F6 next pane, F7 files panes, Shift+F7 spelling and grammar (on, then next issue), F8 outline, F9 read aloud from the caret or the selection, Shift+F9 move tab to a new window, F10 new window (Ctrl+Shift+N too), Ctrl+N new file, F11 theme, F12 open, Shift+F12 recent files. Shift+F5 and Shift+F6 jump to the previous and next `>>` comment. Shift+F1 opens today's journal, Shift+F2 and Shift+F3 step to the day before and after. Shift+F4 locks or unlocks the open file (see below). Ctrl+R (or Shift+F8) reviews the changes suggested after a dictation. Esc stops reading or dictation. Ctrl+Tab and Ctrl+PageUp/PageDown move between tabs.

## Daily journal

With no journal folder set, Shift+F1 opens today's file in notepadfx's own journal folder (`journals/journals` under its home folder, next to `pages` where scratch tabs live; Shift+F11 makes a scratch tab). Or point Settings (F1) at a folder that holds one file per day, such as the journals folder of a notes graph, and give the file name pattern (default `yyyy_MM_dd.md`). `notepadfx journal` opens today's file, making it empty if it is not there yet, and works even when notepadfx is not running; `notepadfx journal -1` is yesterday, `+1` tomorrow, `notepadfx journal 2026-11-04` a given day. In the window, Shift+F1 is today and Shift+F2 / Shift+F3 step to the nearest day before and after that has a file.

## Command line, for people and AI sessions

`notepadfx <file>:<line>` opens a file and selects that line; `notepadfx --help` lists everything. A coding session can read and change the live text of an open file together with the person typing in it (`read`, `append`, `insert`, `replace`), or take exclusive right over a file it opened (`close`, write, open again). To keep other programs from writing a file the person is typing in, `notepadfx lock <file> --owner <name>` (or Shift+F4) holds it: any other program's write fails at once, reading stays free, and sessions change it through the notepadfx commands. See [docs/agents.md](docs/agents.md). Locking works on Windows only.

## Install and update

Download `notepadfx.exe` from the latest release, then run `notepadfx install`: it goes to your user programs folder, on PATH, with Start Menu and Desktop shortcuts. `notepadfx update` updates it; the app also checks once a day and offers the update in its status bar. Install also adds "Open with notepadfx" to Explorer's right-click menu for files and folders; `notepadfx explorer-menu off` (or Settings) removes it.

## Build

Java 25 and Maven. `mvn verify` builds `target/notepadfx.jar` and `target/jr/notepadfx.exe` (a jarrunner launcher with the JVM in-process and an AOT cache).

State lives in `~/prosefx/notepadfx/session.json`.
