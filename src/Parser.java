import java.io.*;
import java.util.*;

/**
 * Parser.java
 * LL(1) predictive stack-based parser.
 *
 * Algorithm:
 *   Initialize: Stack = [$ , StartSymbol]  (StartSymbol on top)
 *   Input: tokens + [$]
 *
 *   Loop until done:
 *     X = stack top,  a = current input token
 *     Case 1: X == $ and a == $          -> ACCEPT
 *     Case 2: X == a (terminal match)    -> pop X, advance input
 *     Case 3: X is non-terminal          -> look up M[X, a]
 *               entry found              -> pop X, push production reversed
 *               entry empty              -> ERROR + panic mode recovery
 *     Case 4: X is terminal, X != a     -> ERROR + deletion recovery
 *
 * A parse tree is built in parallel by mirroring the symbol stack with a node stack.
 */
public class Parser {

    private Grammar      grammar;
    private ParsingTable table;
    private FirstFollow  ff;
    private ErrorHandler errorHandler;

    private List<String[]> traceLog;  // collected trace rows: [step, stack, input, action]

    // =========================================================================
    // RESULT OBJECT
    // =========================================================================

    public static class ParseResult {
        public final boolean        accepted;
        public final Tree           parseTree;
        public final int            errorCount;
        public final List<String[]> trace;

        public ParseResult(boolean accepted, Tree parseTree, int errorCount, List<String[]> trace) {
            this.accepted   = accepted;
            this.parseTree  = parseTree;
            this.errorCount = errorCount;
            this.trace      = trace;
        }
    }

    // =========================================================================
    // CONSTRUCTOR
    // =========================================================================

    public Parser(Grammar grammar, ParsingTable table, FirstFollow ff) {
        this.grammar      = grammar;
        this.table        = table;
        this.ff           = ff;
        this.errorHandler = new ErrorHandler();
    }

    // =========================================================================
    // TOKENISER
    // =========================================================================

    /** Splits a space-separated input string into tokens, stripping any trailing $. */
    public static List<String> tokenize(String line) {
        List<String> tokens = new ArrayList<>();
        for (String tok : line.trim().split("\\s+"))
            if (!tok.isEmpty() && !tok.equals(Grammar.EOF)) tokens.add(tok);
        return tokens;
    }

    // =========================================================================
    // MAIN PARSE
    // =========================================================================

    /**
     * Parses a token list and returns the result including the parse tree and trace.
     * @param tokens     input tokens (without $)
     * @param label      display label for this input string
     */
    public ParseResult parse(List<String> tokens, String label) {
        errorHandler.reset();
        traceLog = new ArrayList<>();

        List<String> input = new ArrayList<>(tokens);
        if (input.isEmpty() || !input.get(input.size() - 1).equals(Grammar.EOF))
            input.add(Grammar.EOF);

        Stack<String>     symStack  = new Stack<>();
        Stack<Tree.TreeNode> nodeStack = new Stack<>();

        symStack.push(Grammar.EOF);
        symStack.push(grammar.getStartSymbol());

        Tree.TreeNode root = new Tree.TreeNode(grammar.getStartSymbol());
        nodeStack.push(null);   // placeholder for $
        nodeStack.push(root);

        int[] pos    = {0};
        int   step   = 1;
        boolean done = false, accepted = false;

        printHeader(label);

        while (!done) {
            String top    = symStack.isEmpty() ? Grammar.EOF : symStack.top();
            String curTok = tokenAt(input, pos[0]);

            // Case 1: both $ → accept
            if (top.equals(Grammar.EOF) && curTok.equals(Grammar.EOF)) {
                addRow(step, symStack, input, pos[0], "ACCEPT");
                accepted = done = true;
            }

            // Case 2: terminal match
            else if (grammar.isTerminal(top) && top.equals(curTok)) {
                addRow(step, symStack, input, pos[0], "Match '" + top + "'");
                symStack.pop();
                nodeStack.pop();
                pos[0]++;
                step++;
            }

            // Case 3: non-terminal — look up table
            else if (grammar.isNonTerminal(top)) {
                List<String> production = table.lookup(top, curTok);

                if (production != null) {
                    addRow(step, symStack, input, pos[0], top + " -> " + String.join(" ", production));
                    symStack.pop();
                    Tree.TreeNode parent = nodeStack.pop();

                    if (production.size() == 1 && production.get(0).equals(Grammar.EPSILON)) {
                        if (parent != null) parent.addChild(new Tree.TreeNode(Grammar.EPSILON));
                    } else {
                        List<Tree.TreeNode> kids = new ArrayList<>();
                        for (String sym : production) {
                            Tree.TreeNode kid = new Tree.TreeNode(sym);
                            if (parent != null) parent.addChild(kid);
                            kids.add(kid);
                        }
                        for (int i = production.size() - 1; i >= 0; i--) {
                            symStack.push(production.get(i));
                            nodeStack.push(kids.get(i));
                        }
                    }
                    step++;

                } else {
                    Set<String> fwX  = new LinkedHashSet<>(ff.getFollow(top));
                    Set<String> fstX = new LinkedHashSet<>(ff.getFirst(top));
                    fstX.remove(Grammar.EPSILON);

                    errorHandler.report(step, pos[0], "Empty table entry", "production for " + top, curTok);
                    String recovery = errorHandler.recoverEmptyEntry(symStack, input, pos, fwX, fstX, top, step);

                    if (!nodeStack.isEmpty() && symStack.size() < nodeStack.size()) nodeStack.pop();
                    addRow(step, symStack, input, pos[0], "ERROR + " + recovery);
                    step++;
                    if (symStack.isEmpty() && pos[0] >= input.size()) done = true;
                }
            }

            // Case 4: terminal mismatch or extra input
            else {
                if (top.equals(Grammar.EOF) && !curTok.equals(Grammar.EOF)) {
                    errorHandler.report(step, pos[0], "Extra input", Grammar.EOF, curTok);
                    addRow(step, symStack, input, pos[0], "ERROR: stack empty, skipping '" + curTok + "'");
                    pos[0]++;
                    step++;
                    if (pos[0] >= input.size()) done = true;
                } else {
                    errorHandler.report(step, pos[0], "Terminal mismatch", top, curTok);
                    String recovery = errorHandler.recoverTerminalMismatch(symStack, top, curTok, step);
                    if (!nodeStack.isEmpty()) nodeStack.pop();
                    addRow(step, symStack, input, pos[0], "ERROR + " + recovery);
                    step++;
                }
            }

            if (step > 20_000) { System.err.println("[Parser] Step limit hit — stopping."); done = true; }
        }

        printTrace();
        printResult(accepted, label);
        errorHandler.printSummary();

        return new ParseResult(accepted, accepted ? new Tree(root) : null,
                errorHandler.getErrorCount(), new ArrayList<>(traceLog));
    }

    // =========================================================================
    // TRACE HELPERS
    // =========================================================================

    private void addRow(int step, Stack<String> stack, List<String> input, int pos, String action) {
        traceLog.add(new String[]{ String.valueOf(step), stack.toString(), buildRemaining(input, pos), action });
    }

    private String buildRemaining(List<String> input, int pos) {
        if (pos >= input.size()) return Grammar.EOF;
        StringBuilder sb = new StringBuilder();
        for (int i = pos; i < input.size(); i++) { if (sb.length() > 0) sb.append(" "); sb.append(input.get(i)); }
        return sb.toString();
    }

    private String tokenAt(List<String> input, int pos) {
        return (pos < input.size()) ? input.get(pos) : Grammar.EOF;
    }

    private void printHeader(String label) {
        System.out.println();
        System.out.println("  ┌─────────────────────────────────────────────────┐");
        System.out.printf( "  │  Parsing: %-38s│%n", clip(label, 38));
        System.out.println("  └─────────────────────────────────────────────────┘");
    }

    private void printTrace() {
        System.out.println();
        System.out.printf("  %-6s │ %-38s │ %-22s │ %s%n", "Step", "Stack (bottom → top)", "Remaining Input", "Action");
        System.out.println("  " + "─".repeat(120));
        for (String[] row : traceLog)
            System.out.printf("  %-6s │ %-38s │ %-22s │ %s%n",
                    row[0], clip(row[1], 38), clip(row[2], 22), row[3]);
    }

    private void printResult(boolean accepted, String label) {
        System.out.println();
        System.out.println(accepted
            ? "  ✓  Result: ACCEPTED — \"" + label + "\""
            : "  ✗  Result: REJECTED — \"" + label + "\"");
    }

    private String clip(String s, int max) {
        return s.length() <= max ? s : "…" + s.substring(s.length() - (max - 1));
    }

    // =========================================================================
    // WRITE TO FILE
    // =========================================================================

    public void writeTrace(PrintWriter pw, String label, boolean accepted, int errCount) {
        pw.println("╔══════════════════════════════════════════════════╗");
        pw.printf( "║  Input: %-40s║%n", clip(label, 40));
        pw.println("╚══════════════════════════════════════════════════╝");
        pw.printf("  %-6s | %-38s | %-22s | %s%n", "Step", "Stack (bottom→top)", "Remaining Input", "Action");
        pw.println("  " + "-".repeat(115));
        for (String[] row : traceLog)
            pw.printf("  %-6s | %-38s | %-22s | %s%n", row[0], row[1], row[2], row[3]);
        pw.println();
        pw.println("  Result: " + (accepted ? "ACCEPTED" : "REJECTED") + "  |  Errors: " + errCount);
        pw.println();
        if (errCount > 0) { errorHandler.writeSummary(pw); pw.println(); }
        pw.println("─".repeat(118));
        pw.println();
    }
}
