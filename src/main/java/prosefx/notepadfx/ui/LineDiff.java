package prosefx.notepadfx.ui;

import java.util.*;

/** A plain line diff for the "disk and editor disagree" question: "- " is the line on disk, "+ " the line here, two lines of context, "..." between stretches. */
final class LineDiff {

    private static final int CONTEXT = 2, LCS_LIMIT = 4_000_000;

    static String of(String disk, String mine) {
        var a = disk.split("\r?\n", -1);
        var b = mine.split("\r?\n", -1);
        var lo = 0;
        while (lo < a.length && lo < b.length && a[lo].equals(b[lo])) lo++;
        var ea = a.length; var eb = b.length;
        while (ea > lo && eb > lo && a[ea - 1].equals(b[eb - 1])) { ea--; eb--; }
        var out = new ArrayList<String>();
        for (var i = Math.max(0, lo - CONTEXT); i < lo; i++) out.add("  " + a[i]);
        if ((long) (ea - lo) * (eb - lo) > LCS_LIMIT) {
            for (var i = lo; i < ea; i++) out.add("- " + a[i]);
            for (var i = lo; i < eb; i++) out.add("+ " + b[i]);
        } else middle(a, lo, ea, b, lo, eb, out);
        for (var i = ea; i < Math.min(a.length, ea + CONTEXT); i++) out.add("  " + a[i]);
        return String.join("\n", out);
    }

    private static void middle(String[] a, int a0, int a1, String[] b, int b0, int b1, List<String> out) {
        var n = a1 - a0; var m = b1 - b0;
        var l = new int[n + 1][m + 1];
        for (var i = n - 1; i >= 0; i--)
            for (var j = m - 1; j >= 0; j--)
                l[i][j] = a[a0 + i].equals(b[b0 + j]) ? l[i + 1][j + 1] + 1 : Math.max(l[i + 1][j], l[i][j + 1]);
        var i = 0; var j = 0; var quiet = 0;
        var tail = new ArrayDeque<String>();
        while (i < n || j < m) {
            if (i < n && j < m && a[a0 + i].equals(b[b0 + j])) {
                var s = "  " + a[a0 + i];
                if (quiet < CONTEXT) out.add(s);
                else { tail.addLast(s); if (tail.size() > CONTEXT) tail.removeFirst(); }
                quiet++; i++; j++;
                continue;
            }
            if (quiet > 2 * CONTEXT) out.add("...");
            if (quiet > CONTEXT) out.addAll(tail);
            tail.clear(); quiet = 0;
            if (j >= m || (i < n && l[i + 1][j] >= l[i][j + 1])) out.add("- " + a[a0 + i++]);
            else out.add("+ " + b[b0 + j++]);
        }
    }

    private LineDiff() {}
}
