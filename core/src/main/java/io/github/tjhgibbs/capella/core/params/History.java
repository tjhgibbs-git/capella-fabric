package io.github.tjhgibbs.capella.core.params;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Undo and redo over immutable states. {@link #commit} records a state once it has settled, so a
 * slider drag is one step rather than one per pixel. The oldest steps fall off past {@code limit}.
 */
public final class History<T> {
    private final int limit;
    private final Deque<T> undo = new ArrayDeque<>();
    private final Deque<T> redo = new ArrayDeque<>();
    private T current;

    public History(int limit) {
        this.limit = limit;
    }

    /** Makes {@code state} current. A new state drops the redo steps; the same one changes nothing. */
    public void commit(T state) {
        if (state.equals(current)) {
            return;
        }
        if (current != null) {
            undo.push(current);
            if (undo.size() > limit) {
                undo.removeLast();
            }
        }
        redo.clear();
        current = state;
    }

    /** Swaps the current state for an equivalent one without making it a step of its own. */
    public void replace(T state) {
        current = state;
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    /** Whether {@code state} differs from the last committed one, so committing it adds a step. */
    public boolean differs(T state) {
        return !state.equals(current);
    }

    /** Steps back and returns the state to restore, or null if there is nothing to undo. */
    public T undo() {
        if (undo.isEmpty()) {
            return null;
        }
        redo.push(current);
        return current = undo.pop();
    }

    /** Steps forward again, or returns null if nothing was undone. */
    public T redo() {
        if (redo.isEmpty()) {
            return null;
        }
        undo.push(current);
        return current = redo.pop();
    }
}
