package io.github.tjhgibbs.capella.core;

import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.params.History;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.PresetFolder;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.params.SavedPreset;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SavedPresetTest {
    @TempDir
    Path dir;
    private final List<String> warnings = new ArrayList<>();

    private PresetFolder folder() {
        PresetFolder f = new PresetFolder(dir.resolve("presets"), warnings::add);
        f.reload();
        return f;
    }

    private static SavedPreset church(String name) {
        return new SavedPreset(name, Presets.get("parish").params(5), false);
    }

    @Test
    void everyBuiltInPresetSurvivesBothTextForms() {
        for (Presets.Preset p : Presets.all()) {
            for (boolean exact : new boolean[]{true, false}) {
                SavedPreset saved = new SavedPreset(p.name(), p.params(77), exact);
                for (String text : List.of(saved.toFile(), saved.toLine(), "```" + saved.toLine() + "```\n", saved.toFile().replace("\n", "\r\n"))) {
                    SavedPreset back = SavedPreset.parse(text);
                    assertEquals(p.name(), back.name());
                    assertEquals(p.params(1).get(Params.TYPE), back.type());
                    assertEquals(exact, back.exact());
                    assertEquals(p.params(exact ? 77 : 123), back.params(123), p.id());
                }
                assertEquals(1, saved.toLine().lines().count());
            }
        }
    }

    @Test
    void aPresetWithoutSettingsIsFine() {
        SavedPreset p = SavedPreset.parse(new SavedPreset("Plain", new BuildingParams().seed(4), false).toLine());
        assertEquals(new BuildingParams().seed(9), p.params(9));
    }

    @Test
    void saysNoToWhatIsNotAPreset() {
        for (String bad : List.of("", "hello", "Capella preset: Abbey | abbey", "name: x\ntype: chapel", "name: x\ntype: car\nparams: height=13",
                "name: x\ntype: chapel\nparams: type=chapel;height=tall", "name: x\ntype: chapel\nparams: type=parish", "name: |\ntype: chapel\nparams: type=chapel",
                "name: x\ntype: cathedral\nparams: " + "height=9;".repeat(2000))) {
            assertThrows(IllegalArgumentException.class, () -> SavedPreset.parse(bad), bad);
        }
    }

    @Test
    void namesAreOneCleanLineAndFileNamesAreSafe() {
        assertEquals("a b c", SavedPreset.cleanName("  a\n b§ |\t c\u0000 "));
        assertEquals(SavedPreset.MAX_NAME, SavedPreset.cleanName("x".repeat(99)).length());
        assertEquals("big_keep_2", SavedPreset.fileName("Big Keep! 2"));
        assertEquals("etc_passwd", SavedPreset.fileName("../../etc/passwd"));
        assertEquals("preset", SavedPreset.fileName("古い城"));
        assertEquals("con_", SavedPreset.fileName("CON"));
        assertEquals("Abbey 3", SavedPreset.freeName("Abbey", List.of("abbey", "Abbey 2")));
        String longName = "y".repeat(SavedPreset.MAX_NAME);
        assertEquals(SavedPreset.MAX_NAME, SavedPreset.freeName(longName, List.of(longName)).length());
    }

    @Test
    void neverOverwritesUnlessAskedTo() throws IOException {
        PresetFolder f = folder();
        var first = f.add(church("Old Church"));
        assertEquals("old_church.txt", first.file().getFileName().toString());
        assertThrows(FileAlreadyExistsException.class, () -> f.add(church("old church")));
        // Another name that would land on the same file, and one a broken file is in the way of.
        assertEquals("old_church_2.txt", f.add(church("Old_Church?")).file().getFileName().toString());
        Files.writeString(first.file().resolveSibling("barn.txt"), "my notes");
        assertEquals("barn_2.txt", f.add(church("Barn")).file().getFileName().toString());
        assertEquals("my notes", Files.readString(first.file().resolveSibling("barn.txt")));

        var replaced = f.replace(first, new SavedPreset("Old Church", Presets.get("parish").params(8), true));
        assertEquals(first.id(), replaced.id());
        assertEquals(first.file(), replaced.file());
        assertEquals(3, f.entries().size());
        assertTrue(folder().named("OLD CHURCH").preset().exact());
    }

    @Test
    void renamingMovesTheFileAndKeepsTheId() throws IOException {
        PresetFolder f = folder();
        var a = f.add(church("Alpha"));
        f.add(church("Beta"));
        assertThrows(FileAlreadyExistsException.class, () -> f.replace(a, a.preset().named("beta")));
        var c = f.replace(a, a.preset().named("Gamma"));
        assertEquals(a.id(), c.id());
        assertFalse(Files.exists(a.file()));
        assertEquals(List.of("Beta", "Gamma"), f.names());
        f.reload();
        assertEquals(List.of("Beta", "Gamma"), f.names());
        assertEquals(c.id(), f.named("Gamma").id());
        // Only the letter case changes: same file.
        assertEquals(c.file(), f.replace(c, c.preset().named("GAMMA")).file());
        assertEquals(List.of("Beta", "GAMMA"), folder().names());
    }

    @Test
    void aDeletedPresetIsGoneButStillKnown() throws IOException {
        PresetFolder f = folder();
        var a = f.add(church("Alpha"));
        f.delete(a);
        assertFalse(Files.exists(a.file()));
        assertEquals(List.of(), f.entries());
        assertEquals("Alpha", f.get(a.id()).preset().name());
        assertNotEquals(a.id(), f.add(church("Alpha")).id());
        assertNull(f.get("parish"));
    }

    @Test
    void readsFilesOthersMadeAndSkipsBrokenOnesOnce() throws IOException {
        Path presets = Files.createDirectories(dir.resolve("presets"));
        String bridge = new SavedPreset("Bridge", Presets.get("stoneviaduct").params(3), true).toFile();
        Files.writeString(presets.resolve("From A Friend (1).txt"), bridge);
        Files.writeString(presets.resolve("copy.txt"), bridge);
        Files.writeString(presets.resolve("broken.txt"), "name: x\ntype: chapel\nparams: type=chapel;height=tall");
        Files.write(presets.resolve("binary.txt"), new byte[]{(byte) 0xFF, (byte) 0xFE, 0});
        Files.writeString(presets.resolve("readme.md"), "not a preset");
        PresetFolder f = folder();
        f.reload();
        assertEquals(List.of("Bridge", "Bridge 2"), f.names());
        assertEquals(BuildingType.STONE_VIADUCT, f.entries().getFirst().preset().type());
        assertEquals(3, f.entries().getFirst().preset().params(99).seed());
        assertEquals(2, warnings.size(), warnings.toString());
    }

    @Test
    void historyCanRelabelTheCurrentStep() {
        var h = new History<String>(10);
        h.commit("a");
        h.commit("b");
        h.replace("B");
        assertFalse(h.differs("B"));
        assertEquals("a", h.undo());
        assertEquals("B", h.redo());
    }
}
