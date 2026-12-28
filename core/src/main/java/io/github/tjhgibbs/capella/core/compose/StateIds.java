package io.github.tjhgibbs.capella.core.compose;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Process-wide interning of block-state strings, so every {@link Cells} shares one id space. 0 is "not ours", 1 is air. */
public final class StateIds {
    public static final int NONE = 0;
    public static final int AIR = 1;
    private static final Map<String, Integer> INDEX = new HashMap<>();
    private static final List<String> NAMES = new ArrayList<>();

    static {
        NAMES.add("");
        INDEX.put("", NONE);
        NAMES.add("minecraft:air");
        INDEX.put("minecraft:air", AIR);
    }

    private StateIds() {
    }

    public static synchronized int of(String state) {
        return INDEX.computeIfAbsent(state, s -> {
            NAMES.add(s);
            return NAMES.size() - 1;
        });
    }

    public static synchronized String name(int id) {
        return NAMES.get(id);
    }

    public static synchronized int count() {
        return NAMES.size();
    }

    public static boolean isAir(String state) {
        return state.equals("minecraft:air") || state.equals("minecraft:cave_air") || state.equals("minecraft:void_air");
    }
}
