import java.util.*;

/**
 * Stack.java
 * Generic stack backed by an ArrayList.
 * Index 0 = bottom (always holds $), last index = top.
 */
public class Stack<T> {

    private List<T> data;

    public Stack() { data = new ArrayList<>(); }

    /** Adds element to the top. */
    public void push(T item) { data.add(item); }

    /** Removes and returns the top element. */
    public T pop() {
        if (isEmpty()) throw new EmptyStackException();
        return data.remove(data.size() - 1);
    }

    /** Returns the top element without removing it. */
    public T top() {
        if (isEmpty()) throw new EmptyStackException();
        return data.get(data.size() - 1);
    }

    public boolean isEmpty() { return data.isEmpty(); }
    public int size()        { return data.size(); }

    /** Returns a snapshot of the stack contents as a list (index 0 = bottom). */
    public List<T> toList() { return new ArrayList<>(data); }

    /** Displays contents from bottom to top (left to right). */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (T item : data) { if (sb.length() > 0) sb.append(" "); sb.append(item); }
        return sb.toString();
    }
}
