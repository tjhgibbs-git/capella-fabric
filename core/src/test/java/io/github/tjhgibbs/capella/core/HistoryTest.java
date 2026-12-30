package io.github.tjhgibbs.capella.core;

import io.github.tjhgibbs.capella.core.params.History;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HistoryTest {
    @Test
    void stepsBackAndForthAndANewStateDropsTheRedos() {
        var h = new History<String>(10);
        h.commit("a");
        h.commit("b");
        h.commit("b");
        h.commit("c");
        assertEquals("b", h.undo());
        assertEquals("a", h.undo());
        assertNull(h.undo());
        assertEquals("b", h.redo());
        assertTrue(h.canRedo());
        assertTrue(h.differs("d"));
        h.commit("d");
        assertFalse(h.canRedo());
        assertNull(h.redo());
        assertEquals("b", h.undo());
    }

    @Test
    void forgetsTheOldestStepsPastTheLimit() {
        var h = new History<Integer>(3);
        for (int i = 0; i < 10; i++) {
            h.commit(i);
        }
        assertEquals(8, h.undo());
        assertEquals(7, h.undo());
        assertEquals(6, h.undo());
        assertFalse(h.canUndo());
    }
}
