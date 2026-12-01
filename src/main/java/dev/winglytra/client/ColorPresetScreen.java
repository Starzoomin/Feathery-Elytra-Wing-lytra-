package dev.winglytra.client;

import dev.winglytra.WingColors;
import dev.winglytra.WingConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Pick the wing colours from a grid: every preset is a card with its name and a strip of its colours (quill -> body
 * -> tip), so you can see them all at once instead of clicking through one by one. The current one is outlined.
 * Picking Custom keeps the colours you're wearing and opens the colour wheel.
 */
public final class ColorPresetScreen extends Screen {
    private static final int CARD_H = 32, GAP = 6;

    private final WingSettingsScreen parent;
    private final List<Button> cards = new ArrayList<>();
    private int cardW, cols, x0, y0;

    public ColorPresetScreen(WingSettingsScreen parent) {
        super(Component.literal("Wing colours"));
        this.parent = parent;
    }

    private static String nameOf(WingColors.Preset p) {
        if (p.id().equals("theme")) return "Theme (" + WingColors.themeName(WingColors.themeSource.get()) + ")";
        if (p.id().equals("rainbow")) return "Rainbow";
        return p.name();
    }

    @Override
    protected void init() {
        cards.clear();
        WingColors.Preset[] presets = WingColors.PRESETS;
        int text = 0;
        for (WingColors.Preset p : presets) text = Math.max(text, this.font.width(nameOf(p)));
        cardW = Math.max(110, text + 20);                                  // fits the widest name in any font
        cols = Math.max(1, Math.min(4, (this.width - 20 + GAP) / (cardW + GAP)));
        int rows = (presets.length + cols - 1) / cols;
        int totalW = cols * cardW + (cols - 1) * GAP, totalH = rows * (CARD_H + GAP) - GAP;
        x0 = this.width / 2 - totalW / 2;
        y0 = Math.max(32, this.height / 2 - (totalH + 34) / 2);

        for (int i = 0; i < presets.length; i++) {
            WingColors.Preset p = presets[i];
            int x = x0 + (i % cols) * (cardW + GAP), y = y0 + (i / cols) * (CARD_H + GAP);
            Button b = Button.builder(Component.empty(), btn -> pick(p)).bounds(x, y, cardW, CARD_H).build();
            cards.add(addRenderableWidget(b));
        }
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(this.width / 2 - 100, y0 + totalH + 12, 200, 20).build());
    }

    private void pick(WingColors.Preset p) {
        WingConfig c = WingConfig.get();
        if (p.id().equals("custom")) {
            if (!"custom".equals(c.colorPreset)) WingSettingsScreen.startCustomFromCurrent();
            this.minecraft.gui.setScreen(new ColorWheelScreen(parent, ColorWheelScreen.Part.MAIN));
            return;
        }
        c.colorPreset = p.id();
        c.save();
        onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        String title = "Wing colours";
        g.text(this.font, title, this.width / 2 - this.font.width(title) / 2, y0 - 18, 0xFFE4DCFF);

        WingConfig c = WingConfig.get();
        String current = c.colorPreset;
        float time = (System.currentTimeMillis() % 1_000_000L) / 50f;
        WingColors.Ramp ramp = new WingColors.Ramp();
        for (int i = 0; i < cards.size(); i++) {
            WingColors.Preset p = WingColors.PRESETS[i];
            Button b = cards.get(i);
            int x = b.getX(), y = b.getY();

            String name = nameOf(p);
            g.text(this.font, name, x + cardW / 2 - this.font.width(name) / 2, y + 6, 0xFFFFFFFF);

            // Colour strip along the bottom of the card, the way the wings would look with this preset.
            c.colorPreset = p.id();
            WingColors.fill(ramp, c, 1f, false, time);
            int sx = x + 6, sw = cardW - 12, sy = y + CARD_H - 10;
            g.fill(sx - 1, sy - 1, sx + sw + 1, sy + 5, 0xFF000000);
            for (int k = 0; k < sw; k++) {
                int col = ramp.flat ? (p.texture() == WingColors.Texture.ORIGINAL ? 0xFF45434F : 0xFFC9C6D6) : ramp.at(k / (float) (sw - 1));
                g.fill(sx + k, sy, sx + k + 1, sy + 4, col);
            }
            if (p.id().equals(current)) {                                   // the one you're wearing
                g.outline(x - 2, y - 2, cardW + 4, CARD_H + 4, 0xFFFFFFFF);
                g.outline(x - 1, y - 1, cardW + 2, CARD_H + 2, 0xFF000000);
            }
        }
        c.colorPreset = current;                                            // put the real setting back
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parent);
    }
}
