import java.io.*;
import java.util.*;

/**
 * FirstFollow.java
 * Computes FIRST and FOLLOW sets for all non-terminals.
 *
 * FIRST rules:
 *   - FIRST(terminal) = { terminal }
 *   - FIRST(epsilon)  = { epsilon }
 *   - FIRST(A) for A -> Y1 Y2 ... Yn: union of FIRST(Yi) minus epsilon,
 *     continuing as long as each Yi can derive epsilon.
 *
 * FOLLOW rules:
 *   - $ is in FOLLOW(start symbol)
 *   - A -> a B b: add FIRST(b)-{epsilon} to FOLLOW(B)
 *   - A -> a B or epsilon in FIRST(b): add FOLLOW(A) to FOLLOW(B)
 */
public class FirstFollow {

    private Grammar grammar;
    private Map<String, Set<String>> firstMap;
    private Map<String, Set<String>> followMap;

    // =========================================================================
    // CONSTRUCTOR
    // =========================================================================

    public FirstFollow(Grammar grammar) {
        this.grammar  = grammar;
        this.firstMap = new LinkedHashMap<>();
        this.followMap = new LinkedHashMap<>();
    }

    // =========================================================================
    // FIRST SET
    // =========================================================================

    public void computeFirst() {
        for (String nt : grammar.getNonTerminals()) firstMap.put(nt, new LinkedHashSet<>());

        boolean changed = true;
        while (changed) {
            changed = false;
            for (String nt : grammar.getNonTerminals()) {
                Set<String> cur = firstMap.get(nt);
                for (List<String> body : grammar.getProductionsFor(nt)) {
                    if (cur.addAll(firstOfSequence(body))) changed = true;
                }
            }
        }
    }

    /** Computes FIRST of an arbitrary sequence of grammar symbols. */
    public Set<String> firstOfSequence(List<String> symbols) {
        Set<String> result = new LinkedHashSet<>();
        if (symbols.isEmpty()) { result.add(Grammar.EPSILON); return result; }

        boolean allEpsilon = true;
        for (String sym : symbols) {
            Set<String> sf = firstOfSymbol(sym);
            for (String s : sf) if (!s.equals(Grammar.EPSILON)) result.add(s);
            if (!sf.contains(Grammar.EPSILON)) { allEpsilon = false; break; }
        }
        if (allEpsilon) result.add(Grammar.EPSILON);
        return result;
    }

    /** FIRST of a single symbol. */
    public Set<String> firstOfSymbol(String sym) {
        if (sym.equals(Grammar.EPSILON)) return new LinkedHashSet<>(Set.of(Grammar.EPSILON));
        if (grammar.isTerminal(sym))     return new LinkedHashSet<>(Set.of(sym));
        return firstMap.getOrDefault(sym, new LinkedHashSet<>());
    }

    public boolean derivesEpsilon(String nt) {
        return firstMap.getOrDefault(nt, Set.of()).contains(Grammar.EPSILON);
    }

    // =========================================================================
    // FOLLOW SET
    // =========================================================================

    public void computeFollow() {
        for (String nt : grammar.getNonTerminals()) followMap.put(nt, new LinkedHashSet<>());
        followMap.get(grammar.getStartSymbol()).add(Grammar.EOF);

        boolean changed = true;
        while (changed) {
            changed = false;
            for (String lhs : grammar.getNonTerminals()) {
                for (List<String> body : grammar.getProductionsFor(lhs)) {
                    for (int i = 0; i < body.size(); i++) {
                        String sym = body.get(i);
                        if (!grammar.isNonTerminal(sym)) continue;

                        Set<String> fwSym   = followMap.get(sym);
                        Set<String> fstRest = firstOfSequence(body.subList(i + 1, body.size()));

                        for (String s : fstRest)
                            if (!s.equals(Grammar.EPSILON) && fwSym.add(s)) changed = true;

                        if (fstRest.contains(Grammar.EPSILON)) {
                            Set<String> fwLhs = followMap.get(lhs);
                            if (fwLhs != null && fwSym.addAll(fwLhs)) changed = true;
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // DISPLAY / OUTPUT
    // =========================================================================

    public void display() {
        System.out.println("\n============================== FIRST Sets ==============================");
        printTable(firstMap);
        System.out.println("\n============================== FOLLOW Sets ==============================");
        printTable(followMap);
    }

    private void printTable(Map<String, Set<String>> sets) {
        System.out.printf("  %-25s | %s%n", "Non-Terminal", "Set");
        System.out.println("  " + "-".repeat(70));
        for (Map.Entry<String, Set<String>> e : sets.entrySet())
            System.out.printf("  %-25s | { %s }%n", e.getKey(), String.join(", ", e.getValue()));
    }

    public void writeToFile(String path) throws IOException {
        PrintWriter pw = new PrintWriter(new FileWriter(path));
        pw.println("============================== FIRST Sets ==============================");
        pw.printf("  %-25s | %s%n", "Non-Terminal", "Set");
        pw.println("  " + "-".repeat(70));
        for (Map.Entry<String, Set<String>> e : firstMap.entrySet())
            pw.printf("  %-25s | { %s }%n", e.getKey(), String.join(", ", e.getValue()));
        pw.println();
        pw.println("============================== FOLLOW Sets ==============================");
        pw.printf("  %-25s | %s%n", "Non-Terminal", "Set");
        pw.println("  " + "-".repeat(70));
        for (Map.Entry<String, Set<String>> e : followMap.entrySet())
            pw.printf("  %-25s | { %s }%n", e.getKey(), String.join(", ", e.getValue()));
        pw.close();
    }

    // =========================================================================
    // GETTERS
    // =========================================================================

    public Map<String, Set<String>> getFirstSets()  { return firstMap; }
    public Map<String, Set<String>> getFollowSets() { return followMap; }
    public Set<String> getFirst(String nt)          { return firstMap.getOrDefault(nt, new LinkedHashSet<>()); }
    public Set<String> getFollow(String nt)         { return followMap.getOrDefault(nt, new LinkedHashSet<>()); }
}
