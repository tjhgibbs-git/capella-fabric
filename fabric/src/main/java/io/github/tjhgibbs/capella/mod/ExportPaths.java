package io.github.tjhgibbs.capella.mod;

import io.github.tjhgibbs.capella.core.export.SchematicFormat;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Where exports are saved. By default each format goes where its tool finds it without copying:
 * <ul>
 *   <li>axiom (.bp): {@code config/axiom/blueprints/Capella}, a folder in Axiom's
 *       blueprint browser;</li>
 *   <li>sponge (.schem): WorldEdit's folder when WorldEdit is installed, else
 *       {@code schematics/} in the game dir;</li>
 *   <li>14eredit: {@code config/14erEdit/schematics}, where {@code /fx schem load} reads;</li>
 *   <li>structure (.nbt): {@code schematics/structures}; copy into a world's
 *       {@code generated/<ns>/structure} to use {@code /place template}.</li>
 * </ul>
 * The player can instead pick one folder for everything ({@code export.folder} in
 * {@code config/capella.properties}, set from the Save dialog). Relative paths are
 * relative to the game directory and {@code ~} is the home directory. The setting is read on
 * whichever side writes the file, so {@code /capella export} on a server uses the server's.
 */
public final class ExportPaths {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(CapellaMod.MOD_ID + ".properties");
    private static String folder = load();

    private ExportPaths() {
    }

    /** Where {@code f} is written now: the custom folder if one is set and valid, else the default. */
    public static Path dirFor(SchematicFormat f) {
        Path custom = customFolder();
        return custom != null ? custom : defaultDirFor(f);
    }

    public static Path defaultDirFor(SchematicFormat f) {
        FabricLoader fl = FabricLoader.getInstance();
        return switch (f.id()) {
            case "axiom" -> fl.getConfigDir().resolve("axiom").resolve("blueprints").resolve("Capella");
            case "14eredit" -> fl.getConfigDir().resolve("14erEdit").resolve("schematics");
            case "structure" -> fl.getGameDir().resolve("schematics").resolve("structures");
            default -> fl.isModLoaded("worldedit")
                    ? fl.getConfigDir().resolve("worldedit").resolve("schematics")
                    : fl.getGameDir().resolve("schematics");
        };
    }

    /** The folder setting as typed; empty means "each format's own folder". */
    public static String folderSetting() {
        return folder;
    }

    /** The custom folder, or null when unset or not a usable path. */
    public static Path customFolder() {
        return folder.isBlank() ? null : resolve(folder);
    }

    /** Resolves a typed folder: {@code ~} is home, relative is under the game dir. Null if not a valid path. */
    public static Path resolve(String text) {
        String s = text.strip();
        if (s.isEmpty()) {
            return null;
        }
        try {
            if (s.equals("~") || s.startsWith("~/") || s.startsWith("~\\")) {
                return Path.of(System.getProperty("user.home")).resolve(s.substring(Math.min(2, s.length()))).normalize();
            }
            Path p = Path.of(s);
            return (p.isAbsolute() ? p : FabricLoader.getInstance().getGameDir().resolve(p)).toAbsolutePath().normalize();
        } catch (InvalidPathException e) {
            return null;
        }
    }

    /** Sets and saves the folder ("" = defaults). */
    public static void setFolder(String text) {
        folder = text == null ? "" : text.strip();
        Properties p = new Properties();
        p.setProperty("export.folder", folder);
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer w = Files.newBufferedWriter(FILE)) {
                p.store(w, "Capella. export.folder: where saved buildings go; empty = each format's own folder");
            }
        } catch (IOException e) {
            CapellaMod.LOG.warn("Could not write {}: {}", FILE, e.toString());
        }
    }

    private static String load() {
        if (!Files.isRegularFile(FILE)) {
            return "";
        }
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(FILE)) {
            p.load(r);
            return p.getProperty("export.folder", "").strip();
        } catch (IOException | RuntimeException e) {
            CapellaMod.LOG.warn("Could not read {}: {}", FILE, e.toString());
            return "";
        }
    }
}
