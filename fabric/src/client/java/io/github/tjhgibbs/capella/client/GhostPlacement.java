package io.github.tjhgibbs.capella.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.ground.Foundations;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.mod.CapellaMod;
import io.github.tjhgibbs.capella.mod.PlaceBuildingPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Placing a building by eye. A {@link Ghost} of it follows the crosshair until it is set down; from
 * then on the player walks around it, turns it and nudges it, and builds it when it looks right. No
 * screen is open meanwhile, so moving and flying work as always. Nothing reaches the server before
 * Build.
 */
final class GhostPlacement {
    /** Coming back from the generator keeps the ghost's spot only if the player is still about. */
    private static final double KEEP_SPOT_WITHIN = 160;
    private static final int FOLLOWING = 0x7FC8FF, SET = 0x8CFF7A, DOOR = 0xFFFFD866;

    private static String params;
    private static Params.BuildingType type;
    private static Component name = Component.empty();
    /** What the server calls it in chat; see {@link PlaceBuildingPayload#label()}. */
    private static String label = "";
    private static boolean active;
    /** The way it runs, as "Build here" takes it from the player: until it is set down it turns with them. */
    private static Direction facing = Direction.NORTH;
    /** Quarter turns clockwise added to the player's direction while it follows them. */
    private static int turned;
    /** Where the threshold goes; null until the crosshair first finds a block. */
    private static BlockPos at;
    private static boolean set;
    private static Level level;

    private static KeyMapping turnKey, fitKey, forward, back, left, right, up, down, buildKey, cancelKey;

    /** These keys only mean anything while a ghost is out, so they clash with nothing the rest of the time. Compose has a screen open. */
    private static final KeyMappingContext WHILE_PLACING = new KeyMappingContext() {
        @Override
        public boolean isActive(Minecraft mc) {
            return active && mc.gui.screen() == null;
        }

        @Override
        public boolean conflicts(KeyMappingContext other) {
            return other == this || other == IN_GAME || other == ALL;
        }
    };

    private GhostPlacement() {
    }

    static void register() {
        turnKey = key("ghost_turn", InputConstants.KEY_R);
        fitKey = key("ghost_fit", InputConstants.KEY_V);
        forward = key("ghost_forward", InputConstants.KEY_UP);
        back = key("ghost_back", InputConstants.KEY_DOWN);
        left = key("ghost_left", InputConstants.KEY_LEFT);
        right = key("ghost_right", InputConstants.KEY_RIGHT);
        up = key("ghost_up", InputConstants.KEY_PAGEUP);
        down = key("ghost_down", InputConstants.KEY_PAGEDOWN);
        buildKey = key("ghost_build", InputConstants.KEY_RETURN);
        cancelKey = key("ghost_cancel", InputConstants.KEY_BACKSPACE);
        // Before the game reads its own keys, so the click that sets the ghost down places no block.
        ClientTickEvents.START_CLIENT_TICK.register(GhostPlacement::tick);
        LevelExtractionEvents.END_EXTRACTION.register(context -> draw(Minecraft.getInstance()));
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,
                Identifier.fromNamespaceAndPath(CapellaMod.MOD_ID, "ghost_keys"), GhostPlacement::drawKeys);
    }

    private static KeyMapping key(String id, int code) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.capella." + id,
                InputConstants.Type.KEYBOARD, code, CapellaClient.CATEGORY), WHILE_PLACING);
    }

    /**
     * Shows a ghost of this building. If one was set down and the player only went back to the
     * generator to change it, the new building takes the same spot and direction.
     */
    static void start(BuildingParams building, String presetLabel, Component presetName) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        boolean keep = set && at != null && level == mc.level && mc.player.blockPosition().closerThan(at, KEEP_SPOT_WITHIN);
        if (!keep) {
            set = false;
            at = null;
            turned = 0;
            facing = mc.player.getDirection();
        }
        level = mc.level;
        params = building.encode();
        type = building.get(Params.TYPE);
        name = presetName;
        label = presetLabel;
        for (KeyMapping k : List.of(turnKey, fitKey, forward, back, left, right, up, down, buildKey, cancelKey)) clicks(k);
        active = true;
    }

    /** Puts the ghost away but remembers its spot, for a trip to the generator. */
    static void suspend() {
        active = false;
    }

    static void stop() {
        active = false;
        set = false;
        at = null;
        level = null;
    }

    private static Ghost ghost() {
        return Ghost.of(params, turns());
    }

    /** The turn the server gives a building sent off facing this way. */
    private static int turns() {
        return BuildingGenerator.turnsFacing(facing.get2DDataValue());
    }

    private static int clicks(KeyMapping k) {
        int n = 0;
        while (k.consumeClick()) n++;
        return n;
    }

    private static void tick(Minecraft mc) {
        if (level != null && mc.level != level) stop(); // left the world, or changed dimension
        if (!active || mc.player == null) return;
        if (!GeneratorScreen.canPlaceOnServer(mc)) {
            say(mc, Component.translatable("capella.msg.need_creative"));
            stop();
            return;
        }
        if (Ghost.failed(params, turns())) {
            say(mc, Component.translatable("capella.ghost.failed"));
            stop();
            return;
        }
        if (mc.gui.screen() != null) return;

        BlockPos aimed = GeneratorScreen.aimed(mc, type.harbour());
        if (!set) {
            if (aimed != null) at = aimed;
            facing = turn(mc.player.getDirection(), turned);
        }
        if (clicks(mc.options.keyUse) > 0 && aimed != null) {
            at = aimed;
            set = true;
            sound(mc, Holder.direct(SoundEvents.ITEM_FRAME_PLACE), 0.9f);
        }
        mc.options.keyUse.setDown(false);
        int spin = clicks(turnKey) * (mc.hasShiftDown() ? -1 : 1);
        if (spin != 0) {
            turned = Math.floorMod(turned + spin, 4);
            facing = turn(facing, spin);
            sound(mc, SoundEvents.UI_BUTTON_CLICK, 1.2f);
        }
        if (clicks(fitKey) % 2 == 1 && Foundations.suit(type)) {
            ClientPrefs.fitGround = !ClientPrefs.fitGround;
            ClientPrefs.save();
            sound(mc, SoundEvents.UI_BUTTON_CLICK, ClientPrefs.fitGround ? 1.2f : 0.9f);
        }
        nudge(mc);
        if (clicks(cancelKey) > 0) {
            stop();
            return;
        }
        if (clicks(buildKey) > 0 && at != null) build(mc);
    }

    /** Sends it off as it stands, once it is known not to be too big to build unasked. */
    private static void build(Minecraft mc) {
        Ghost ghost = ghost();
        if (ghost == null) return; // the list of keys says it is still being generated
        if (!mc.player.blockPosition().closerThan(at, CapellaMod.MAX_PLACE_DISTANCE)) {
            say(mc, Component.translatable("capella.msg.too_far"));
            return;
        }
        if (!BigBuildScreen.isBig(ghost.shape.volume())) {
            send(mc);
            return;
        }
        set = true;
        mc.setScreenAndShow(new BigBuildScreen(null, ghost.shape.volume(), () -> {
            mc.setScreenAndShow(null);
            if (active && at != null && GeneratorScreen.canPlaceOnServer(mc)) send(mc);
        }, () -> {
            suspend();
            GeneratorScreen.openToSave();
        }));
    }

    private static void send(Minecraft mc) {
        ClientPlayNetworking.send(new PlaceBuildingPayload(params, at, facing.get2DDataValue(), label, ClientPrefs.fitGround));
        sound(mc, SoundEvents.DEEPSLATE_BRICKS.placeSound().orElseThrow(), 0.7f);
        stop();
    }

    private static Direction turn(Direction from, int quarters) {
        return Direction.from2DDataValue(Math.floorMod(from.get2DDataValue() + quarters, 4)); // it takes -1 for 1
    }

    /** Arrows push the ghost away from, towards or across the way the player is facing. */
    private static void nudge(Minecraft mc) {
        Direction ahead = mc.player.getDirection();
        int along = clicks(forward) - clicks(back), across = clicks(right) - clicks(left), rise = clicks(up) - clicks(down);
        if (at == null || along == 0 && across == 0 && rise == 0) return;
        set = true;
        at = at.relative(ahead, along).relative(ahead.getClockWise(), across).above(rise);
        sound(mc, SoundEvents.UI_BUTTON_CLICK, rise > 0 ? 1.4f : rise < 0 ? 0.8f : 1.0f);
    }

    private static void sound(Minecraft mc, Holder<SoundEvent> event, float pitch) {
        mc.getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, 0.5f));
    }

    private static void say(Minecraft mc, Component text) {
        mc.player.sendOverlayMessage(text);
    }

    // ---- drawing -------------------------------------------------------------------------------

    private static void draw(Minecraft mc) {
        if (!active || at == null || mc.level != level) return;
        int tint = set ? SET : FOLLOWING;
        // The threshold's outline and the way out of the door show through everything, so spot and direction are never in doubt.
        Gizmos.cuboid(at, GizmoStyle.stroke(0xFF000000 | tint, 3)).setAlwaysOnTop();
        Vec3 door = Vec3.atCenterOf(at);
        Gizmos.arrow(door, door.relative(facing.getOpposite(), 6), DOOR, 4).setAlwaysOnTop();
        Ghost ghost = ghost();
        if (ghost != null) ghost.draw(at.getX(), at.getY(), at.getZ(), mc.gameRenderer.mainCamera().position(), tint);
    }

    /** What each key does, down the left edge. Follows the player's own bindings. */
    private static void drawKeys(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.gui.screen() != null || mc.level != level) return;
        List<Component[]> rows = new ArrayList<>();
        row(rows, set ? "move" : "set", mc.options.keyUse.getTranslatedKeyMessage());
        row(rows, "turn", turnKey.getTranslatedKeyMessage());
        if (Foundations.suit(type)) row(rows, ClientPrefs.fitGround ? "fit_on" : "fit_off", fitKey.getTranslatedKeyMessage());
        row(rows, "nudge", join(forward, back, left, right));
        row(rows, "height", join(up, down));
        row(rows, "build", buildKey.getTranslatedKeyMessage());
        row(rows, "edit", CapellaClient.openKey.getTranslatedKeyMessage());
        row(rows, "cancel", cancelKey.getTranslatedKeyMessage());
        Font font = mc.font;
        Component status = Component.translatable(at == null ? "capella.ghost.aim"
                : ghost() == null ? "capella.ghost.wait" : set ? "capella.ghost.is_set" : "capella.ghost.following");
        int keys = 0, texts = 0;
        for (Component[] r : rows) {
            keys = Math.max(keys, font.width(r[0]));
            texts = Math.max(texts, font.width(r[1]));
        }
        int w = Math.max(keys + 6 + texts, Math.max(font.width(name), font.width(status)));
        int line = font.lineHeight + 2, h = line * (rows.size() + 2) + 4;
        int x = 8, y = Math.max(8, (g.guiHeight() - h) / 2);
        g.fill(x - 4, y - 4, x + w + 4, y + h + 2, 0xA0000000);
        g.text(font, name, x, y, 0xFFFFFFFF);
        g.text(font, status, x, y + line, 0xFF000000 | (set ? SET : FOLLOWING));
        y += line * 2 + 4;
        for (Component[] r : rows) {
            g.text(font, r[0], x, y, 0xFFFFE08A);
            g.text(font, r[1], x + keys + 6, y, 0xFFE0E0E0);
            y += line;
        }
    }

    private static void row(List<Component[]> rows, String what, Component key) {
        rows.add(new Component[]{key, Component.translatable("capella.ghost." + what)});
    }

    /** The four arrows as arrows; anything rebound by name. */
    private static Component join(KeyMapping... keys) {
        String[] arrows = {"↑", "↓", "←", "→"};
        var out = Component.empty();
        for (int i = 0; i < keys.length; i++) {
            if (i > 0) out.append(" ");
            out.append(keys.length == 4 && keys[i].isDefault() ? Component.literal(arrows[i]) : keys[i].getTranslatedKeyMessage());
        }
        return out;
    }
}
