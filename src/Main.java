import java.io.*;
import java.util.*;

/**
 * Main.java
 * Entry point — CS4031 Compiler Construction, Assignment 02.
 *
 * Student : Muhammad Ruhan Kamran
 * Roll No : 23i-0062
 * Class   : CS-A
 * Course  : CS4031 Compiler Construction
 *
 * ─────────────────────────────────────────────────────────────
 * HOW TO RUN IN ECLIPSE:
 *   1. Right-click Main.java -> Run As -> Run Configurations
 *   2. Arguments tab -> Program arguments:
 *        input/grammar2.txt  input/input_valid.txt
 *   3. Working directory -> Other -> Workspace -> LL1Parser
 *
 * GRAMMAR FILE FORMAT:
 *   NonTerminal -> body1 | body2 | ...
 *   Non-terminals start with uppercase. Use "epsilon" or "@" for empty.
 *
 * INPUT FILE FORMAT:
 *   One input string per line, tokens space-separated. No trailing $.
 * ─────────────────────────────────────────────────────────────
 */
public class Main {

    private static final String OUT_DIR = "output/";

    public static void main(String[] args) {
        printBanner();

        if (args.length < 2) { printUsage(); return; }

        String grammarPath = args[0];
        String inputPath   = args[1];

        System.out.println("  Grammar file : " + grammarPath);
        System.out.println("  Input file   : " + inputPath);
        System.out.println();

        new File(OUT_DIR).mkdirs();

        try {
            // Step 1: Read grammar
            printStep(1, "Reading Grammar");
            Grammar g = new Grammar();
            g.readFromFile(grammarPath);
            g.display("Original Grammar");

            // Step 2: Left Factoring
            printStep(2, "Left Factoring");
            g.applyLeftFactoring();
            g.display("After Left Factoring");
            g.writeToFile(OUT_DIR + "grammar_transformed.txt", false, "After Left Factoring");

            // Step 3: Left Recursion Removal
            printStep(3, "Left Recursion Removal");
            g.removeLeftRecursion();
            g.display("After Left Recursion Removal");
            g.writeToFile(OUT_DIR + "grammar_transformed.txt", true, "After Left Recursion Removal");

            // Step 4: FIRST and FOLLOW
            printStep(4, "Computing FIRST and FOLLOW Sets");
            FirstFollow ff = new FirstFollow(g);
            ff.computeFirst();
            ff.computeFollow();
            ff.display();
            ff.writeToFile(OUT_DIR + "first_follow_sets.txt");

            // Step 5: Parsing Table
            printStep(5, "Building LL(1) Parsing Table");
            ParsingTable pt = new ParsingTable(g, ff);
            pt.display();
            pt.writeToFile(OUT_DIR + "parsing_table.txt");

            if (!pt.isLL1()) {
                System.out.println("  [WARNING] Grammar has LL(1) conflicts — using first entry per conflict.");
                System.out.println();
            }

            // Step 6: Parse input strings
            printStep(6, "Parsing Input Strings");
            List<String> inputLines = loadLines(inputPath);
            if (inputLines.isEmpty()) { System.out.println("  [INFO] Input file is empty."); return; }

            Parser      parser      = new Parser(g, pt, ff);
            PrintWriter traceWriter = new PrintWriter(new FileWriter(OUT_DIR + "parsing_trace.txt"));
            PrintWriter treeWriter  = new PrintWriter(new FileWriter(OUT_DIR + "parse_trees.txt"));

            int accepted = 0, rejected = 0;
            for (int i = 0; i < inputLines.size(); i++) {
                String line = inputLines.get(i).trim();
                if (line.isEmpty()) continue;

                System.out.println();
                System.out.println("  ── String " + (i + 1) + " ──────────────────────────────────────");
                System.out.println("     Input: \"" + line + "\"");

                List<String>       toks   = Parser.tokenize(line);
                Parser.ParseResult result = parser.parse(toks, line);

                parser.writeTrace(traceWriter, line, result.accepted, result.errorCount);

                if (result.accepted && result.parseTree != null) {
                    System.out.println();
                    System.out.println("  Parse Tree:");
                    result.parseTree.display();
                    result.parseTree.writeToFile(treeWriter, line);
                    accepted++;
                } else {
                    rejected++;
                    treeWriter.println("(rejected) Input: \"" + line + "\"");
                    treeWriter.println();
                }
            }

            traceWriter.close();
            treeWriter.close();
            printSummary(accepted, rejected);

        } catch (FileNotFoundException e) {
            System.err.println("  [ERROR] File not found: " + e.getMessage());
        } catch (IOException e) {
            System.err.println("  [ERROR] I/O error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private static List<String> loadLines(String path) throws IOException {
        List<String> lines = new ArrayList<>();
        BufferedReader br  = new BufferedReader(new FileReader(path));
        String line;
        while ((line = br.readLine()) != null) {
            line = line.trim();
            if (!line.isEmpty() && !line.startsWith("#")) lines.add(line);
        }
        br.close();
        return lines;
    }

    private static void printStep(int n, String title) {
        System.out.println("  ┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄");
        System.out.println("  Step " + n + ":  " + title);
        System.out.println("  ┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄");
    }

    private static void printBanner() {
        System.out.println();
        System.out.println("  ╔══════════════════════════════════════════════════╗");
        System.out.println("  ║       LL(1) Parser — CS4031 Assignment 02        ║");
        System.out.println("  ║   Left Factoring + Left Recursion + FIRST/FOLLOW ║");
        System.out.println("  ║         Parsing Table + Stack Parser + Trees     ║");
        System.out.println("  ╚══════════════════════════════════════════════════╝");
        System.out.println();
    }

    private static void printSummary(int accepted, int rejected) {
        System.out.println();
        System.out.println("  ╔══════════════════════════════════════╗");
        System.out.println("  ║              SUMMARY                 ║");
        System.out.println("  ╠══════════════════════════════════════╣");
        System.out.printf( "  ║  Strings accepted  :  %-14d║%n", accepted);
        System.out.printf( "  ║  Strings rejected  :  %-14d║%n", rejected);
        System.out.printf( "  ║  Total             :  %-14d║%n", accepted + rejected);
        System.out.println("  ╠══════════════════════════════════════╣");
        System.out.println("  ║  Output written to:  output/         ║");
        System.out.println("  ║    grammar_transformed.txt           ║");
        System.out.println("  ║    first_follow_sets.txt             ║");
        System.out.println("  ║    parsing_table.txt                 ║");
        System.out.println("  ║    parsing_trace.txt                 ║");
        System.out.println("  ║    parse_trees.txt                   ║");
        System.out.println("  ╚══════════════════════════════════════╝");
        System.out.println();
    }

    private static void printUsage() {
        System.out.println("  Usage: java Main <grammar_file> <input_file>");
        System.out.println("  Example: java Main input/grammar2.txt input/input_valid.txt");
    }
}
