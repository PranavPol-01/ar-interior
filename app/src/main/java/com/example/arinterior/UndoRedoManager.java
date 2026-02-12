package com.example.arinterior;

import java.util.Stack;

/**
 * Generic undo/redo manager using the Command pattern.
 */
public class UndoRedoManager {

    public interface Action {
        void execute();

        void undo();

        String getDescription();
    }

    private final Stack<Action> undoStack = new Stack<>();
    private final Stack<Action> redoStack = new Stack<>();
    private static final int MAX_STACK_SIZE = 20;

    private ChangeListener listener;

    public interface ChangeListener {
        void onStackChanged(boolean canUndo, boolean canRedo);
    }

    public void setChangeListener(ChangeListener listener) {
        this.listener = listener;
    }

    /**
     * Execute an action and push it onto the undo stack.
     */
    public void executeAction(Action action) {
        action.execute();
        undoStack.push(action);
        redoStack.clear();

        // Trim stack if too large
        if (undoStack.size() > MAX_STACK_SIZE) {
            undoStack.remove(0);
        }
        notifyChange();
    }

    /**
     * Undo the last action.
     */
    public boolean undo() {
        if (undoStack.isEmpty())
            return false;
        Action action = undoStack.pop();
        action.undo();
        redoStack.push(action);
        notifyChange();
        return true;
    }

    /**
     * Redo the last undone action.
     */
    public boolean redo() {
        if (redoStack.isEmpty())
            return false;
        Action action = redoStack.pop();
        action.execute();
        undoStack.push(action);
        notifyChange();
        return true;
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public void clear() {
        undoStack.clear();
        redoStack.clear();
        notifyChange();
    }

    private void notifyChange() {
        if (listener != null) {
            listener.onStackChanged(canUndo(), canRedo());
        }
    }
}
