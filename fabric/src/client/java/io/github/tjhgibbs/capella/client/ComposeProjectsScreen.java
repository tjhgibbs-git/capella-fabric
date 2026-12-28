package io.github.tjhgibbs.capella.client;

import io.github.tjhgibbs.capella.core.compose.JsonOut;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Compose mode's projects in this world: open, start, rename, finish with, or take one down. */
final class ComposeProjectsScreen extends Screen {
    private static final int W = 260;
    private final ComposeScreen editor;
    private final ScrollColumn list = new ScrollColumn();
    private EditBox name;

    ComposeProjectsScreen(ComposeScreen editor) {
        super(Component.translatable("capella.compose.projects"));
        this.editor = editor;
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("capella.compose.projects." + key, args);
    }

    private static Tooltip tip(String key) {
        return Tooltip.create(tr(key));
    }

    private int x() {
        return (width - W) / 2;
    }

    private int top() {
        return Math.max(6, height / 2 - 115);
    }

    private int bottom() {
        return Math.min(height - 6, height / 2 + 115);
    }

    void updated() {
        rebuildWidgets();
    }

    @Override
    protected void init() {
        int x = x() + 8, w = W - 16, y = top() + 20;
        boolean open = ComposeClient.project != null;
        if (open) {
            name = new EditBox(font, x, y, w - 64, 18, tr("name"));
            name.setMaxLength(48);
            name.setValue(ComposeClient.project.name);
            addRenderableWidget(name);
            addRenderableWidget(Button.builder(tr("rename"), b -> ComposeClient.send(new JsonOut().put("op", "rename").put("name", name.getValue())))
                    .bounds(x + w - 62, y, 62, 18).build());
            y += 21;
            int half = (w - 2) / 2;
            Button keep = addRenderableWidget(Button.builder(tr("release"), b -> ask("release")).bounds(x, y, half, 18).tooltip(tip("release.tip")).build());
            keep.active = !ComposeClient.busy;
            addRenderableWidget(Button.builder(tr("delete"), b -> ask("delete")).bounds(x + half + 2, y, w - half - 2, 18).tooltip(tip("delete.tip")).build());
            y += 21;
            addRenderableWidget(Button.builder(tr("land"), b -> {
                ComposeClient.op("land");
                back();
            }).bounds(x, y, w, 18).tooltip(tip("land.tip")).build());
            y += 24;
        }
        list.clear();
        list.bounds(x, y, w, bottom() - 30 - y);
        for (ComposeClient.Listing p : ComposeClient.projects) {
            ListRow row = new ListRow(tr("row", p.name(), p.pieces()), list.innerWidth(), () -> ComposeClient.project != null && ComposeClient.project.id.equals(p.id()), () -> {
                ComposeClient.send(new JsonOut().put("op", "open").put("id", p.id()));
                back();
            });
            list.add(addRenderableWidget(row), ListRow.HEIGHT);
        }
        list.layout();
        int half = (w - 2) / 2, by = bottom() - 26;
        addRenderableWidget(Button.builder(tr("new"), b -> {
            ComposeClient.send(new JsonOut().put("op", "new").put("name", tr("default").getString()));
            back();
        }).bounds(x, by, half, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> back()).bounds(x + half + 2, by, w - half - 2, 20).build());
    }

    private void ask(String op) {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreenAndShow(new ConfirmScreen(yes -> {
            if (yes) {
                ComposeClient.op(op);
                back();
            } else mc.setScreenAndShow(this);
        }, tr(op + ".ask", ComposeClient.project.name), tr(op + ".tip")));
    }

    private void back() {
        Minecraft.getInstance().setScreenAndShow(editor);
    }

    @Override
    public void onClose() {
        back();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        return list.contains(mx, my) && list.mouseScrolled(sy) || super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        g.fill(0, 0, width, height, 0x60000000);
        g.fill(x(), top(), x() + W, bottom(), 0xE0101418);
        g.outline(x(), top(), W, bottom() - top(), 0x40FFFFFF);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        g.centeredText(font, title, width / 2, top() + 7, 0xFFFFD866);
        list.extract(g, font);
    }
}
