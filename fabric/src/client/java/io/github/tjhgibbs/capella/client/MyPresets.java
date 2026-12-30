package io.github.tjhgibbs.capella.client;

import io.github.tjhgibbs.capella.core.export.Exporter;
import io.github.tjhgibbs.capella.core.params.PresetFolder;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.mod.CapellaMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;

/**
 * The player's own presets ({@code config/capella/presets/}), and what the generator
 * screen asks of any preset by id, whether it came with the mod or not.
 */
final class MyPresets {
    static final PresetFolder FOLDER = new PresetFolder(
            FabricLoader.getInstance().getConfigDir().resolve(CapellaMod.MOD_ID).resolve("presets"), CapellaMod.LOG::warn);
    /** Whether the group is unfolded in the preset list, for this game session. */
    static boolean open = true;

    private MyPresets() {
    }

    static boolean isMine(String id) {
        return FOLDER.get(id) != null;
    }

    /** Whether the group has any rows to show. */
    static boolean showing() {
        return open && !FOLDER.entries().isEmpty();
    }

    /** The preset's settings, with {@code seed} unless the player saved it with a seed of its own. */
    static BuildingParams params(String id, long seed) {
        PresetFolder.Entry mine = FOLDER.get(id);
        return mine != null ? mine.preset().params(seed) : Presets.get(id).params(seed);
    }

    static Component name(String id) {
        PresetFolder.Entry mine = FOLDER.get(id);
        return mine != null ? Component.literal(mine.preset().name()) : Component.translatableWithFallback("capella.preset." + id, id);
    }

    /** What the server calls it in chat: an id it knows, or the player's name for it. */
    static String label(String id) {
        PresetFolder.Entry mine = FOLDER.get(id);
        return mine != null ? mine.preset().name() : id;
    }

    /** The start of the names of schematics made from it. */
    static String fileName(String id) {
        PresetFolder.Entry mine = FOLDER.get(id);
        return mine != null ? Exporter.safeName(mine.preset().name()) : id;
    }
}
