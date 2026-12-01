package dev.winglytra.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.winglytra.WingColors;
import dev.winglytra.WingConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Colour wheel for the custom wing colours. Hue goes around the wheel, saturation from the centre out, and the bar
 * beside it sets brightness. Tabs switch between the quill (Root), body (Main) and tip colours; the hex box takes
 * exact codes. Every change applies to the wings right away (and switches the preset to Custom); Cancel puts back
 * what you had when you opened it.
 */
public final class ColorWheelScreen extends Screen {
    public enum Part {
        ROOT("Root", "the quill end of each feather"), MAIN("Main", "the body of the feathers"), TIP("Tip", "the feather tips");
        final String label, hint;
        Part(String label, String hint) { this.label = label; this.hint = hint; }
    }

    private static final int TEX = 128;                 // wheel texture size
    private static final int SIZE = 128;                // drawn size on screen
    private static final Identifier WHEEL_ID = Identifier.fromNamespaceAndPath("winglytra", "color_wheel");
    private static DynamicTexture wheel;
    private static float wheelV = -1;                   // brightness the texture was last drawn at

    private final WingSettingsScreen parent;
    private Part part;
    private final String origRoot, origMain, origTip, origPreset;
    private float h, s, v;
    private int wheelX, wheelY, barX, barY, rightX;
    private EditBox hexBox;
    private boolean typing;                              // the hex box is updating itself: don't feed it back
    private enum Drag { NONE, WHEEL, BAR }
    private Drag drag = Drag.NONE;

    public ColorWheelScreen(WingSettingsScreen parent, Part part) {
        super(Component.literal("Wing colour"));
        this.parent = parent;
        this.part = part;
        WingConfig c = WingConfig.get();
        origRoot = c.customRoot; origMain = c.customMain; origTip = c.customTip; origPreset = c.colorPreset;
        loadPart();
    }

    // ---------------------------------------------------------------- state

    private String get(Part p) {
        WingConfig c = WingConfig.get();
        return switch (p) { case ROOT -> c.customRoot; case MAIN -> c.customMain; case TIP -> c.customTip; };
    }

    private void set(Part p, String hex) {
        WingConfig c = WingConfig.get();
        switch (p) { case ROOT -> c.customRoot = hex; case MAIN -> c.customMain = hex; case TIP -> c.customTip = hex; }
        c.colorPreset = "custom";
    }

    private static int fallback(Part p) {
        return switch (p) { case ROOT -> 0x3A1470; case MAIN -> 0xA77CFF; case TIP -> 0xF4C8FF; };
    }

    private int color() { return WingColors.hsv(h, s, v); }

    private void loadPart() {
        float[] hsv = WingColors.toHsv(WingColors.parse(get(part), fallback(part)));
        h = hsv[0]; s = hsv[1]; v = hsv[2];
    }

    /** The colour changed from the wheel or bar: store it and show it in the hex box. */
    private void changed() {
        String hex = WingColors.hex(color());
        set(part, hex);
        if (hexBox != null) { typing = true; hexBox.setValue(hex); typing = false; }
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void init() {
        int total = SIZE + 10 + 12 + 16 + 150;
        wheelX = this.width / 2 - total / 2;
        wheelY = Math.max(52, this.height / 2 - SIZE / 2 - 6);
        barX = wheelX + SIZE + 10;
        barY = wheelY;
        rightX = barX + 12 + 16;

        // Tabs for the three colours
        int tabW = 0;                                     // wide enough for "[ Main ]" in whatever font is loaded
        for (Part p : Part.values()) tabW = Math.max(tabW, this.font.width("[ " + p.label + " ]") + 16);
        tabW = Math.max(60, tabW);
        int tabsX = this.width / 2 - (tabW * 3 + 8) / 2;
        for (Part p : Part.values()) {
            int i = p.ordinal();
            Button b = Button.builder(Component.literal(p == part ? "[ " + p.label + " ]" : p.label), btn -> {
                WingConfig.get().save();
                part = p;
                loadPart();
                rebuild();
            }).bounds(tabsX + i * (tabW + 4), wheelY - 30, tabW, 20).build();
            addRenderableWidget(b);
        }

        hexBox = new EditBox(this.font, rightX, wheelY + 58, 90, 20, Component.literal("Hex colour"));
        hexBox.setMaxLength(7);
        hexBox.setHint(Component.literal("#RRGGBB"));
        hexBox.setValue(WingColors.hex(color()));
        hexBox.setResponder(text -> {
            if (typing || !WingColors.isColor(text)) return;
            float[] hsv = WingColors.toHsv(WingColors.parse(text, 0));
            h = hsv[0]; s = hsv[1]; v = hsv[2];
            set(part, WingColors.hex(color()));
            WingConfig.get().save();
        });
        addRenderableWidget(hexBox);

        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(rightX, wheelY + SIZE - 44, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> {
            WingConfig c = WingConfig.get();
            c.customRoot = origRoot; c.customMain = origMain; c.customTip = origTip; c.colorPreset = origPreset;
            c.save();
            onClose();
        }).bounds(rightX, wheelY + SIZE - 20, 150, 20).build());
    }

    private void rebuild() { this.clearWidgets(); this.init(); }

    // ---------------------------------------------------------------- the wheel texture

    /** Draws (or redraws, when brightness changed) the hue/saturation wheel at the current brightness. */
    private void ensureWheel() {
        if (wheel == null) {
            wheel = new DynamicTexture(() -> "Wing-Lytra colour wheel", new NativeImage(TEX, TEX, true));
            Minecraft.getInstance().getTextureManager().register(WHEEL_ID, wheel);
            wheelV = -1;
        }
        if (Math.abs(wheelV - v) < 0.002f) return;
        NativeImage img = wheel.getPixels();
        float c = (TEX - 1) / 2f, r = TEX / 2f - 1f;
        for (int y = 0; y < TEX; y++) for (int x = 0; x < TEX; x++) {
            float dx = x - c, dy = y - c, d = (float) Math.sqrt(dx * dx + dy * dy);
            float a = Math.max(0, Math.min(1, r - d + 0.5f));             // smooth edge
            if (a <= 0) { img.setPixel(x, y, 0); continue; }
            float hue = (float) (Math.atan2(dy, dx) / (2 * Math.PI));
            if (hue < 0) hue += 1;
            int rgb = WingColors.hsv(hue, Math.min(1, d / r), v);
            img.setPixel(x, y, ((int) (a * 255) << 24) | rgb);
        }
        wheel.upload();
        wheelV = v;
    }

    // ---------------------------------------------------------------- mouse

    private boolean onWheel(double mx, double my) {
        double cx = wheelX + SIZE / 2.0, cy = wheelY + SIZE / 2.0;
        return Math.hypot(mx - cx, my - cy) <= SIZE / 2.0 + 3;
    }

    private boolean onBar(double mx, double my) {
        return mx >= barX - 2 && mx <= barX + 14 && my >= barY - 3 && my <= barY + SIZE + 3;
    }

    private void pickWheel(double mx, double my) {
        double cx = wheelX + SIZE / 2.0, cy = wheelY + SIZE / 2.0, dx = mx - cx, dy = my - cy;
        float hue = (float) (Math.atan2(dy, dx) / (2 * Math.PI));
        h = hue < 0 ? hue + 1 : hue;
        s = (float) Math.min(1, Math.hypot(dx, dy) / (SIZE / 2.0));
        if (v < 0.05f) v = 1f;                     // picking a colour while fully dark would look like nothing happened
        changed();
    }

    private void pickBar(double my) {
        v = (float) Math.max(0, Math.min(1, 1 - (my - barY) / SIZE));
        changed();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        if (e.button() == 0 && onWheel(e.x(), e.y())) { drag = Drag.WHEEL; pickWheel(e.x(), e.y()); return true; }
        if (e.button() == 0 && onBar(e.x(), e.y())) { drag = Drag.BAR; pickBar(e.y()); return true; }
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (drag == Drag.WHEEL) { pickWheel(e.x(), e.y()); return true; }
        if (drag == Drag.BAR) { pickBar(e.y()); return true; }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (drag != Drag.NONE) { drag = Drag.NONE; WingConfig.get().save(); return true; }
        return super.mouseReleased(e);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        ensureWheel();
        String title = part.label + " colour";
        g.text(this.font, title, this.width / 2 - this.font.width(title) / 2, wheelY - 46, 0xFFE4DCFF);

        // Wheel, and a ring marker where the colour sits on it
        g.blit(RenderPipelines.GUI_TEXTURED, WHEEL_ID, wheelX, wheelY, 0, 0, SIZE, SIZE, TEX, TEX, TEX, TEX);
        int mx = wheelX + SIZE / 2 + Math.round((float) Math.cos(h * 2 * Math.PI) * s * SIZE / 2f);
        int my = wheelY + SIZE / 2 + Math.round((float) Math.sin(h * 2 * Math.PI) * s * SIZE / 2f);
        ring(g, mx, my, 3);

        // Brightness bar: full colour at the top fading to black
        for (int i = 0; i < SIZE; i++) {
            int c = WingColors.hsv(h, s, 1 - i / (float) (SIZE - 1));
            g.fill(barX, barY + i, barX + 12, barY + i + 1, 0xFF000000 | c);
        }
        g.outline(barX - 1, barY - 1, 14, SIZE + 2, 0xFF000000);
        int by = barY + Math.round((1 - v) * (SIZE - 1));
        g.fill(barX - 3, by - 1, barX + 15, by + 2, 0xFF000000);
        g.fill(barX - 2, by, barX + 14, by + 1, 0xFFFFFFFF);

        // Preview: what it was when you opened this, and what it is now
        int was = WingColors.parse(switch (part) { case ROOT -> origRoot; case MAIN -> origMain; case TIP -> origTip; }, fallback(part));
        g.text(this.font, "Before", rightX, wheelY, 0xFFB8B0D8);
        g.text(this.font, "Now", rightX + 76, wheelY, 0xFFB8B0D8);
        swatch(g, rightX, wheelY + 12, 70, 20, was);
        swatch(g, rightX + 76, wheelY + 12, 74, 20, color());
        g.text(this.font, "Hex", rightX + 96, wheelY + 64, 0xFFB8B0D8);

        // The whole feather ramp as the wings will show it (quill -> body -> tip)
        WingColors.Ramp ramp = new WingColors.Ramp();
        WingColors.fill(ramp, WingConfig.get(), 1f, false, 0);
        int fx = wheelX, fy = wheelY + SIZE + 14, fw = rightX + 150 - wheelX;
        for (int i = 0; i < fw; i++) g.fill(fx + i, fy, fx + i + 1, fy + 6, ramp.at(i / (float) (fw - 1)));
        g.outline(fx - 1, fy - 1, fw + 2, 8, 0xFF000000);
        String hint = "Editing " + part.hint + ". Drag on the wheel and the bar.";
        g.text(this.font, hint, this.width / 2 - this.font.width(hint) / 2, fy + 14, 0xFF9C93C0);
    }

    private static void swatch(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF000000 | rgb);
    }

    /** A small hollow marker: black outside, white inside, readable on any colour. */
    private static void ring(GuiGraphicsExtractor g, int x, int y, int r) {
        g.outline(x - r - 1, y - r - 1, 2 * r + 3, 2 * r + 3, 0xFF000000);
        g.outline(x - r, y - r, 2 * r + 1, 2 * r + 1, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        WingConfig.get().save();
        parent.refresh();
        this.minecraft.gui.setScreen(parent);
    }
}
