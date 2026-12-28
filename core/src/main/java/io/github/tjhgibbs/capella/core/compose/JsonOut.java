package io.github.tjhgibbs.capella.core.compose;

import java.util.Map;

/** Writes one JSON object, in call order; and typed, forgiving reads from {@code util.Json}'s maps. */
public final class JsonOut {
    private final StringBuilder b = new StringBuilder("{");

    private JsonOut key(String k) {
        if (b.length() > 1) b.append(',');
        b.append(quote(k)).append(':');
        return this;
    }

    public JsonOut put(String k, String v) {
        key(k).b.append(quote(v));
        return this;
    }

    public JsonOut put(String k, long v) {
        key(k).b.append(v);
        return this;
    }

    public JsonOut put(String k, double v) {
        key(k).b.append(v);
        return this;
    }

    public JsonOut put(String k, boolean v) {
        key(k).b.append(v);
        return this;
    }

    /** {@code json} is already JSON. */
    public JsonOut raw(String k, String json) {
        key(k).b.append(json);
        return this;
    }

    @Override
    public String toString() {
        return b + "}";
    }

    public static String quote(String s) {
        StringBuilder q = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') q.append('\\').append(c);
            else if (c < 0x20) q.append(String.format("\\u%04x", (int) c));
            else q.append(c);
        }
        return q.append('"').toString();
    }

    public static int integer(Map<String, Object> o, String k, int or) {
        return o.get(k) instanceof Number n ? n.intValue() : or;
    }

    public static double number(Map<String, Object> o, String k, double or) {
        return o.get(k) instanceof Number n ? n.doubleValue() : or;
    }

    public static String string(Map<String, Object> o, String k, String or) {
        return o.get(k) instanceof String s ? s : or;
    }

    public static boolean bool(Map<String, Object> o, String k, boolean or) {
        return o.get(k) instanceof Boolean v ? v : or;
    }

    public static <E extends Enum<E>> E choice(Map<String, Object> o, String k, Class<E> type, E or) {
        if (o.get(k) instanceof String s) for (E e : type.getEnumConstants()) if (e.name().equals(s)) return e;
        return or;
    }
}
