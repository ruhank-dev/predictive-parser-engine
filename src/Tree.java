import java.io.*;
import java.util.*;

/**
 * Tree.java
 * Parse tree built incrementally during LL(1) parsing.
 *
 * Each node stores a grammar symbol label and an ordered list of children.
 * Leaf nodes have no children (terminals and epsilon).
 *
 * Output uses Unicode box-drawing for a readable tree view:
 *   Expr
 *   ├── Term
 *   │   └── Factor
 *   │       └── id
 *   └── ExprPrime
 *       └── epsilon
 */
public class Tree {

    // =========================================================================
    // TREE NODE
    // =========================================================================

    public static class TreeNode {
        public String         label;
        public List<TreeNode> children;

        public TreeNode(String label) {
            this.label    = label;
            this.children = new ArrayList<>();
        }

        public void addChild(TreeNode child) { children.add(child); }
        public boolean isLeaf()              { return children.isEmpty(); }
    }

    // =========================================================================
    // TREE WRAPPER
    // =========================================================================

    private TreeNode root;

    public Tree(TreeNode root) { this.root = root; }
    public TreeNode getRoot()  { return root; }

    // =========================================================================
    // DISPLAY
    // =========================================================================

    public void display() {
        if (root == null) { System.out.println("  [empty tree]"); return; }
        System.out.println();
        System.out.println("  " + root.label);
        renderChildren(root, "  ");
    }

    private void renderChildren(TreeNode node, String indent) {
        for (int i = 0; i < node.children.size(); i++) {
            boolean last = (i == node.children.size() - 1);
            TreeNode child = node.children.get(i);
            System.out.println(indent + (last ? "└── " : "├── ") + child.label);
            renderChildren(child, indent + (last ? "    " : "│   "));
        }
    }

    // =========================================================================
    // WRITE TO FILE
    // =========================================================================

    public void writeToFile(PrintWriter pw, String inputStr) {
        pw.println("--- Parse tree for: \"" + inputStr + "\" ---");
        if (root == null) { pw.println("  [empty tree]"); pw.println(); return; }
        pw.println("  " + root.label);
        writeChildren(pw, root, "  ");
        pw.println();
    }

    private void writeChildren(PrintWriter pw, TreeNode node, String indent) {
        for (int i = 0; i < node.children.size(); i++) {
            boolean last = (i == node.children.size() - 1);
            TreeNode child = node.children.get(i);
            pw.println(indent + (last ? "└── " : "├── ") + child.label);
            writeChildren(pw, child, indent + (last ? "    " : "│   "));
        }
    }

    // =========================================================================
    // TRAVERSALS
    // =========================================================================

    /** Returns all node labels in preorder traversal. */
    public List<String> preorder() {
        List<String> out = new ArrayList<>();
        traversePreorder(root, out);
        return out;
    }

    private void traversePreorder(TreeNode node, List<String> out) {
        if (node == null) return;
        out.add(node.label);
        for (TreeNode child : node.children) traversePreorder(child, out);
    }

    /** Returns leaf labels only, excluding epsilon nodes (the parsed string). */
    public List<String> yield() {
        List<String> out = new ArrayList<>();
        collectLeaves(root, out);
        return out;
    }

    private void collectLeaves(TreeNode node, List<String> out) {
        if (node == null) return;
        if (node.isLeaf() && !node.label.equals(Grammar.EPSILON)) out.add(node.label);
        for (TreeNode child : node.children) collectLeaves(child, out);
    }
}
