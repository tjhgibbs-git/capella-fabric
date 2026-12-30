package io.github.tjhgibbs.capella.core.params;

import io.github.tjhgibbs.capella.core.params.Params.BuildingType;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A player's own preset, and its two text forms: a small file, and one line for the clipboard.
 * Both hold the name, the type and the {@link BuildingParams#encode() encoded} settings. The seed is
 * only written when the player wants this exact one back; without it a preset keeps whatever seed
 * is in use, as the built-in ones do.
 */
public final class SavedPreset {
    public static final int MAX_NAME = 40;
    /** What the server accepts, and far more than every setting written out needs. */
    static final int MAX_PARAMS = 8192;
    private static final String LINE_START = "Capella preset";
    private static final String HEADER = "# Capella preset. To share it, copy this file into someone's config/capella/presets folder.";
    /** Names Windows will not have as a file, whatever the extension. */
    private static final Pattern RESERVED = Pattern.compile("con|prn|aux|nul|(com|lpt)[0-9]");

    private final String name;
    private final BuildingParams params;
    private final boolean exact;

    /** @param exact whether the seed belongs to the preset */
    public SavedPreset(String name, BuildingParams params, boolean exact) {
        this.name = cleanName(name);
        if (this.name.isEmpty()) {
            throw new IllegalArgumentException("no name");
        }
        this.params = params.copy();
        this.exact = exact;
        if (!exact) {
            this.params.seed(0);
        }
    }

    public String name() {
        return name;
    }

    public BuildingType type() {
        return params.get(Params.TYPE);
    }

    public boolean exact() {
        return exact;
    }

    /** The settings to load: with the preset's own seed if it has one, else with {@code seed}. */
    public BuildingParams params(long seed) {
        BuildingParams p = params.copy();
        return exact ? p : p.seed(seed);
    }

    public SavedPreset named(String newName) {
        return new SavedPreset(newName, params, exact);
    }

    /** One line of ordinary text without control or formatting characters or the clipboard form's separator; may be empty. */
    public static String cleanName(String typed) {
        StringBuilder sb = new StringBuilder();
        typed.codePoints().map(c -> Character.isWhitespace(c) ? ' ' : c)
                .filter(c -> c != '|' && c != '§' && !Character.isISOControl(c) && Character.getType(c) != Character.FORMAT)
                .limit(MAX_NAME * 4L).forEach(sb::appendCodePoint);
        String s = sb.toString().replaceAll(" +", " ").strip();
        if (s.length() > MAX_NAME) {
            // Not through the middle of a character that takes two.
            s = s.substring(0, Character.isHighSurrogate(s.charAt(MAX_NAME - 1)) ? MAX_NAME - 1 : MAX_NAME).strip();
        }
        return s;
    }

    /** Whether two names are the same to a player: letter case does not tell presets apart. */
    public static boolean sameName(String a, String b) {
        return cleanName(a).equalsIgnoreCase(cleanName(b));
    }

    /** {@code name}, or with a number behind it if one of {@code taken} is the same. */
    public static String freeName(String name, List<String> taken) {
        String clean = cleanName(name), free = clean;
        for (int i = 2; taken.stream().anyMatch(free::equalsIgnoreCase); i++) {
            String end = " " + i;
            free = cleanName(clean.substring(0, Math.min(clean.length(), MAX_NAME - end.length()))) + end;
        }
        return free;
    }

    /** The start of a file name any system accepts: lower-case letters, digits, '_' and '-'. */
    public static String fileName(String name) {
        String s = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]+", "_").replaceAll("^[_-]+|[_-]+$", "");
        return s.isEmpty() ? "preset" : RESERVED.matcher(s).matches() ? s + "_" : s;
    }

    // ---- text ----------------------------------------------------------------------------------

    public String toFile() {
        return HEADER + "\nname: " + name + "\ntype: " + type().id() + "\nparams: " + settings() + "\n";
    }

    public String toLine() {
        return LINE_START + ": " + name + " | " + type().id() + " | " + settings();
    }

    private String settings() {
        String all = params.encode();
        int end = all.indexOf(';');
        return exact ? all : end < 0 ? "" : all.substring(end + 1);
    }

    /**
     * Reads either form, forgiving what chat apps and editors add around it.
     *
     * @throws IllegalArgumentException saying what is wrong with it
     */
    public static SavedPreset parse(String text) {
        String t = text.replace("\uFEFF", "").strip().replaceAll("^[`\"]+|[`\"]+$", "").strip();
        if (t.regionMatches(true, 0, LINE_START + ":", 0, LINE_START.length() + 1)) {
            String[] parts = t.substring(LINE_START.length() + 1).split("\\|", 3);
            if (parts.length < 3) {
                throw new IllegalArgumentException("part of the line is missing");
            }
            return of(parts[0], parts[1], parts[2]);
        }
        String name = null, type = null, params = null;
        for (String line : t.split("\\R")) {
            int colon = line.indexOf(':');
            if (line.isBlank() || line.stripLeading().startsWith("#") || colon < 0) {
                continue;
            }
            String value = line.substring(colon + 1);
            switch (line.substring(0, colon).strip().toLowerCase(Locale.ROOT)) {
                case "name" -> name = value;
                case "type" -> type = value;
                case "params" -> params = value;
                default -> {
                    // Something a newer version writes.
                }
            }
        }
        if (name == null || type == null || params == null) {
            throw new IllegalArgumentException("needs a name, a type and params");
        }
        return of(name, type, params);
    }

    private static SavedPreset of(String name, String type, String settings) {
        // Lines wrapped on the way arrive with breaks in them, and no setting has any of its own.
        String s = settings.replaceAll("\\R", "").strip();
        if (s.length() > MAX_PARAMS) {
            throw new IllegalArgumentException("params are too long");
        }
        BuildingType t = Params.TYPE.parse(type);
        BuildingParams p = BuildingParams.decode(s);
        if (p.get(Params.TYPE) != t) {
            throw new IllegalArgumentException("type is " + t.id() + " but the params are for " + p.get(Params.TYPE).id());
        }
        boolean exact = List.of(s.split(";")).stream().anyMatch(e -> e.strip().startsWith("seed="));
        return new SavedPreset(name, p, exact);
    }
}
