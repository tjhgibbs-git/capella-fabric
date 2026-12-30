package io.github.tjhgibbs.capella.core.params;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * The player's own presets: a folder with one small text file each ({@link SavedPreset#toFile}).
 * Files dropped in by hand count too, whatever they are called. One that cannot be read is left
 * alone and reported once.
 */
public final class PresetFolder {
    private static final String EXTENSION = ".txt";
    private static final int MAX_FILE = 64 * 1024;

    /** A preset in the folder. The id stays the same for as long as the game runs, also when it is renamed or replaced. */
    public record Entry(String id, Path file, SavedPreset preset) {
    }

    private final Path dir;
    private final Consumer<String> warn;
    private final Set<String> warned = new HashSet<>();
    private final Map<Path, String> ids = new HashMap<>();
    /** Every preset seen, by id: undo can go back to one that has been deleted since. */
    private final Map<String, Entry> known = new HashMap<>();
    private List<Entry> entries = List.of();

    public PresetFolder(Path dir, Consumer<String> warn) {
        this.dir = dir;
        this.warn = warn;
    }

    /** By name, as last read. */
    public List<Entry> entries() {
        return entries;
    }

    public List<String> names() {
        return entries.stream().map(e -> e.preset().name()).toList();
    }

    /** The preset with this id, even if it is gone by now; null if there never was one. */
    public Entry get(String id) {
        return known.get(id);
    }

    /** The preset a player would call {@code name}, or null. */
    public Entry named(String name) {
        return entries.stream().filter(e -> SavedPreset.sameName(e.preset().name(), name)).findFirst().orElse(null);
    }

    /** Reads the folder again, to notice files that were added or taken away. */
    public void reload() {
        List<Path> files = List.of();
        if (Files.isDirectory(dir)) {
            try (Stream<Path> all = Files.list(dir)) {
                files = all.filter(f -> f.getFileName().toString().endsWith(EXTENSION) && Files.isRegularFile(f)).sorted().toList();
            } catch (IOException | RuntimeException e) {
                warnOnce("Could not read " + dir + ": " + e);
            }
        }
        List<Entry> read = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (Path file : files) {
            try {
                if (Files.size(file) > MAX_FILE) {
                    throw new IllegalArgumentException("the file is too large");
                }
                SavedPreset p = SavedPreset.parse(Files.readString(file, StandardCharsets.UTF_8));
                // Two files may well hold the same name once they are passed around.
                p = p.named(SavedPreset.freeName(p.name(), names));
                names.add(p.name());
                read.add(remember(file, p));
            } catch (IOException | RuntimeException e) {
                warnOnce("Skipped preset " + file + ": " + e.getMessage());
            }
        }
        entries = sorted(read);
    }

    /**
     * Writes a preset under a name nothing in the folder has.
     *
     * @throws FileAlreadyExistsException if there is one of that name; {@link #replace} it instead
     */
    public Entry add(SavedPreset preset) throws IOException {
        if (named(preset.name()) != null) {
            throw new FileAlreadyExistsException(preset.name());
        }
        return put(remember(create(preset), preset));
    }

    /** Overwrites {@code old} with {@code preset}, which takes over its id. The file follows the name. */
    public Entry replace(Entry old, SavedPreset preset) throws IOException {
        Entry same = named(preset.name());
        if (same != null && !same.id().equals(old.id())) {
            throw new FileAlreadyExistsException(preset.name());
        }
        Path file = old.file();
        if (SavedPreset.sameName(old.preset().name(), preset.name())) {
            Path tmp = Files.createTempFile(dir, ".preset", ".tmp");
            try {
                Files.writeString(tmp, preset.toFile());
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(tmp);
            }
        } else {
            file = create(preset);
            Files.deleteIfExists(old.file());
            ids.remove(old.file());
            ids.put(file, old.id());
        }
        return put(remember(file, preset));
    }

    public void delete(Entry entry) throws IOException {
        Files.deleteIfExists(entry.file());
        ids.remove(entry.file());
        entries = entries.stream().filter(e -> !e.id().equals(entry.id())).toList();
    }

    /** Writes a new file, passing over names that are in use, if only by something unreadable. */
    private Path create(SavedPreset preset) throws IOException {
        Files.createDirectories(dir);
        String base = SavedPreset.fileName(preset.name());
        for (int i = 1; ; i++) {
            Path file = dir.resolve(base + (i == 1 ? "" : "_" + i) + EXTENSION);
            try {
                Files.writeString(file, preset.toFile(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
                return file;
            } catch (FileAlreadyExistsException e) {
                if (i >= 1000) {
                    throw e;
                }
            }
        }
    }

    private Entry remember(Path file, SavedPreset preset) {
        // The colon keeps these apart from the ids of built-in presets.
        String id = ids.computeIfAbsent(file, f -> "my:" + (known.size() + 1));
        Entry e = new Entry(id, file, preset);
        known.put(id, e);
        return e;
    }

    private Entry put(Entry entry) {
        List<Entry> all = new ArrayList<>(entries);
        all.removeIf(e -> e.id().equals(entry.id()));
        all.add(entry);
        entries = sorted(all);
        return entry;
    }

    private static List<Entry> sorted(List<Entry> all) {
        return all.stream().sorted(Comparator.comparing(e -> e.preset().name(), String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private void warnOnce(String message) {
        if (warned.add(message)) {
            warn.accept(message);
        }
    }
}
