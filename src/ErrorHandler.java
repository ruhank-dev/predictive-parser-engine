import java.util.*;

/**
 * ErrorHandler.java
 * Detects, records, and recovers from parse errors using Panic Mode recovery.
 *
 * Error categories:
 *   EMPTY_ENTRY       - no production in M[NT, token]
 *   TERMINAL_MISMATCH - stack top is terminal T but current input is not T
 *   EXTRA_INPUT       - stack emptied but input tokens remain
 *
 * Panic Mode strategy:
 *   Empty entry: if current token in FOLLOW(X) -> pop X
 *                else skip tokens until FIRST(X) or FOLLOW(X) found
 *   Terminal mismatch: pop the expected terminal from the stack
 */
public class ErrorHandler {

    // =========================================================================
    // ERROR RECORD
    // =========================================================================

    public static class ParseError {
        public final int    step;
        public final int    position;
        public final String kind;
        public final String expected;
        public final String actual;
        public final String message;

        public ParseError(int step, int position, String kind, String expected, String actual) {
            this.step     = step;
            this.position = position;
            this.kind     = kind;
            this.expected = expected;
            this.actual   = actual;
            this.message  = String.format(
                "[ERROR #%d] Step %d, pos %d | %s | Expected: %s | Found: %s",
                step, step, position, kind, expected, actual);
        }
    }

    // =========================================================================
    // FIELDS
    // =========================================================================

    private List<ParseError> errorLog;

    // =========================================================================
    // CONSTRUCTOR
    // =========================================================================

    public ErrorHandler() { errorLog = new ArrayList<>(); }

    public void reset() { errorLog.clear(); }

    // =========================================================================
    // REPORT
    // =========================================================================

    public ParseError report(int step, int pos, String kind, String expected, String actual) {
        ParseError e = new ParseError(step, pos, kind, expected, actual);
        errorLog.add(e);
        System.out.println("  *** " + e.message);
        return e;
    }

    // =========================================================================
    // PANIC MODE RECOVERY — empty table entry
    // =========================================================================

    /**
     * Called when M[X, currentToken] is empty.
     * Strategy A: if current token in FOLLOW(X), pop X.
     * Strategy B: skip tokens until FIRST(X) or FOLLOW(X), then retry or pop.
     */
    public String recoverEmptyEntry(Stack<String> symStack, List<String> tokens,
                                     int[] pos, Set<String> followX, Set<String> firstX, String x, int step) {
        String cur = safeToken(tokens, pos[0]);

        if (followX.contains(cur)) {
            symStack.pop();
            return "RECOVERY (A): popped " + x + " — '" + cur + "' in FOLLOW(" + x + ")";
        }

        List<String> skipped = new ArrayList<>();
        while (pos[0] < tokens.size()) {
            String tok = tokens.get(pos[0]);
            if (firstX.contains(tok) || followX.contains(tok)) break;
            skipped.add(tok);
            pos[0]++;
        }

        String skipStr  = skipped.isEmpty() ? "(none)" : String.join(", ", skipped);
        String newToken = safeToken(tokens, pos[0]);

        if (firstX.contains(newToken)) {
            return "RECOVERY (B): skipped [" + skipStr + "], retrying " + x + " with '" + newToken + "'";
        }
        if (followX.contains(newToken)) {
            symStack.pop();
            return "RECOVERY (B): skipped [" + skipStr + "], popped " + x + " — '" + newToken + "' in FOLLOW";
        }

        symStack.pop();
        return "RECOVERY (B): skipped [" + skipStr + "], popped " + x + " (no sync token found)";
    }

    // =========================================================================
    // TERMINAL MISMATCH RECOVERY
    // =========================================================================

    /** Pops the mismatched terminal from the stack (deletion recovery). */
    public String recoverTerminalMismatch(Stack<String> symStack, String expected, String found, int step) {
        symStack.pop();
        return "RECOVERY: deleted expected '" + expected + "' from stack — found '" + found + "' in input";
    }

    // =========================================================================
    // SUMMARY
    // =========================================================================

    public void printSummary() {
        System.out.println();
        if (errorLog.isEmpty()) {
            System.out.println("  Errors: 0");
        } else {
            System.out.println("  Total errors: " + errorLog.size());
            for (ParseError e : errorLog) System.out.println("    " + e.message);
        }
    }

    public void writeSummary(java.io.PrintWriter pw) {
        if (errorLog.isEmpty()) {
            pw.println("  Errors: 0");
        } else {
            pw.println("  Total errors: " + errorLog.size());
            for (ParseError e : errorLog) pw.println("    " + e.message);
        }
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private String safeToken(List<String> tokens, int pos) {
        return (pos < tokens.size()) ? tokens.get(pos) : Grammar.EOF;
    }

    // =========================================================================
    // GETTERS
    // =========================================================================

    public int getErrorCount()           { return errorLog.size(); }
    public List<ParseError> getErrors()  { return errorLog; }
    public boolean hasErrors()           { return !errorLog.isEmpty(); }
}
