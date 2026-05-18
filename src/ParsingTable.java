import java.io.*;
import java.util.*;

/**
 * ParsingTable.java
 * Builds the LL(1) predictive parsing table M[NonTerminal][Terminal].
 *
 * Construction rule for each production A -> body:
 *   1. For each terminal a in FIRST(body): add A->body to M[A, a]
 *   2. If epsilon in FIRST(body): for each b in FOLLOW(A), add A->body to M[A, b]
 *
 * Conflicts (more than one entry per cell) indicate the grammar is not LL(1).
 */
public class ParsingTable {

    private Grammar     grammar;
    private FirstFollow ff;

    // cell[NT][terminal] = list of productions (size > 1 means conflict)
    private Map<String, Map<String, List<List<String>>>> cell;

    private List<String> terminalOrder;
    private boolean grammarIsLL1 = true;

    // =========================================================================
    // CONSTRUCTOR
    // =========================================================================

    public ParsingTable(Grammar grammar, FirstFollow ff) {
        this.grammar       = grammar;
        this.ff            = ff;
        this.cell          = new LinkedHashMap<>();
        this.terminalOrder = new ArrayList<>();
        gatherTerminals();
        populate();
    }

    // =========================================================================
    // BUILDING
    // =========================================================================

    private void gatherTerminals() {
        terminalOrder.addAll(grammar.getAllTerminals());
        if (!terminalOrder.contains(Grammar.EOF)) terminalOrder.add(Grammar.EOF);
    }

    private void populate() {
        for (String nt : grammar.getNonTerminals()) {
            Map<String, List<List<String>>> row = new LinkedHashMap<>();
            for (String t : terminalOrder) row.put(t, new ArrayList<>());
            cell.put(nt, row);
        }

        for (String nt : grammar.getNonTerminals()) {
            for (List<String> body : grammar.getProductionsFor(nt)) {
                Set<String> fstBody = ff.firstOfSequence(body);

                for (String sym : fstBody)
                    if (!sym.equals(Grammar.EPSILON)) insertEntry(nt, sym, body);

                if (fstBody.contains(Grammar.EPSILON))
                    for (String sym : ff.getFollow(nt)) insertEntry(nt, sym, body);
            }
        }
    }

    private void insertEntry(String nt, String terminal, List<String> prod) {
        Map<String, List<List<String>>> row = cell.get(nt);
        if (row == null) return;
        row.computeIfAbsent(terminal, k -> { terminalOrder.add(k); return new ArrayList<>(); });

        List<List<String>> slot = row.get(terminal);
        if (!isDuplicate(slot, prod)) {
            slot.add(prod);
            if (slot.size() > 1) {
                grammarIsLL1 = false;
                System.err.println("[CONFLICT] M[" + nt + ", " + terminal + "] has " + slot.size() + " entries");
            }
        }
    }

    private boolean isDuplicate(List<List<String>> slot, List<String> prod) {
        for (List<String> p : slot) if (p.equals(prod)) return true;
        return false;
    }

    // =========================================================================
    // LOOKUP
    // =========================================================================

    /** Returns the production for M[nt][terminal], or null if the cell is empty. */
    public List<String> lookup(String nt, String terminal) {
        Map<String, List<List<String>>> row = cell.get(nt);
        if (row == null) return null;
        List<List<String>> slot = row.get(terminal);
        return (slot == null || slot.isEmpty()) ? null : slot.get(0);
    }

    // =========================================================================
    // DISPLAY / OUTPUT
    // =========================================================================

    public void display() {
        System.out.println("\n============================== LL(1) Parsing Table ==============================");
        System.out.println("  Status: " + (grammarIsLL1 ? "Grammar IS LL(1) ✓" : "Grammar is NOT LL(1) — conflicts exist ✗"));
        System.out.println();

        int ntW  = grammar.getNonTerminals().stream().mapToInt(String::length).max().orElse(12) + 2;
        int colW = 24;

        System.out.printf("  %-" + ntW + "s |", "Non-Terminal");
        for (String t : terminalOrder) System.out.printf(" %-" + colW + "s|", t);
        System.out.println();
        System.out.println("  " + "-".repeat(ntW + 2 + (colW + 1) * terminalOrder.size() + 1));

        for (String nt : grammar.getNonTerminals()) {
            System.out.printf("  %-" + ntW + "s |", nt);
            Map<String, List<List<String>>> row = cell.get(nt);
            for (String t : terminalOrder) {
                List<List<String>> slot = (row != null) ? row.get(t) : null;
                String entry = buildCellString(nt, slot, colW);
                System.out.printf(" %-" + colW + "s|", entry);
            }
            System.out.println();
        }
        System.out.println();
    }

    private String buildCellString(String nt, List<List<String>> slot, int maxLen) {
        if (slot == null || slot.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < slot.size(); k++) {
            sb.append(nt).append("->").append(String.join(" ", slot.get(k)));
            if (k < slot.size() - 1) sb.append("/");
        }
        String s = sb.toString();
        return s.length() > maxLen ? s.substring(0, maxLen - 1) + "~" : s;
    }

    public void writeToFile(String path) throws IOException {
        PrintWriter pw = new PrintWriter(new FileWriter(path));
        pw.println("Grammar is " + (grammarIsLL1 ? "LL(1) - no conflicts" : "NOT LL(1) - conflicts detected"));
        pw.println();
        int ntW  = grammar.getNonTerminals().stream().mapToInt(String::length).max().orElse(12) + 2;
        int colW = 26;
        pw.printf("  %-" + ntW + "s |", "Non-Terminal");
        for (String t : terminalOrder) pw.printf(" %-" + colW + "s|", t);
        pw.println();
        pw.println("  " + "-".repeat(ntW + 2 + (colW + 1) * terminalOrder.size() + 1));
        for (String nt : grammar.getNonTerminals()) {
            pw.printf("  %-" + ntW + "s |", nt);
            Map<String, List<List<String>>> row = cell.get(nt);
            for (String t : terminalOrder) {
                List<List<String>> slot = (row != null) ? row.get(t) : null;
                pw.printf(" %-" + colW + "s|", buildCellString(nt, slot, colW));
            }
            pw.println();
        }
        pw.close();
    }

    // =========================================================================
    // GETTERS
    // =========================================================================

    public boolean isLL1()             { return grammarIsLL1; }
    public List<String> getTerminals() { return terminalOrder; }
    public Map<String, Map<String, List<List<String>>>> getTable() { return cell; }
}
