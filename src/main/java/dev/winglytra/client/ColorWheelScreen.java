package dev.winglytra.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.winglytra.WingColors;
import dev.winglytra.WingConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Colour wheel for the custom wing colours, in the same glass panel as the settings. Hue goes around the wheel,
 * saturation from the centre out, and the bar beside it sets brightness. Tabs switch between the quill (Root), body
 * (Main) and tip colours; the hex field takes exact codes. Every change applies to the wings right away (and switches
 * the preset to Custom); Cancel puts back what you had when you opened it.
 */
public final class ColorWheelScreen extends PanelScreen {
    public enum Part {
        ROOT("Root", "the quill end of each feather"), MAIN("Main", "the body of the feathers"), TIP("Tip", "the feather tips");
        final String label, hint;
        Part(String label, String hint) { this.label = label; this.hint = hint; }
    }

    private static final int TEX = 128;                 // wheel texture size
    private static final int SIZE = 112;                // drawn size
    private static final Identifier WHEEL_ID = Identifier.fromNamespaceAndPath("winglytra", "color_wheel");
    private static DynamicTexture wheel;
    private static float wheelV = -1;                   // brightness the texture was last drawn at

    private final WingSettingsScreen parent;
    private Part part;
    private final String origRoot, origMain, origTip, origPreset;
    private float hue, sat, val;
    private int px, py, pw, ph, wheelX, wheelY, barX, barY, rightX, rightW, tabW, tabsX, tabsY;
    private int mouseX, mouseY;
    private enum Drag { NONE, WHEEL, BAR }
    private Drag drag = Drag.NONE;
    // hex field
    private String hexText = "";
    private boolean hexFocused;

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

    private int color() { return WingColors.hsv(hue, sat, val); }

    private void loadPart() {
        float[] hsv = WingColors.toHsv(WingColors.parse(get(part), fallback(part)));
        hue = hsv[0]; sat = hsv[1]; val = hsv[2];
        hexText = WingColors.hex(color());
    }

    /** The colour changed from the wheel or bar: store it and show it in the hex field. */
    private void changed() {
        String hex = WingColors.hex(color());
        set(part, hex);
        hexText = hex;
    }

    @Override protected void applyLook() { WingSettingsScreen.applyWingLook(); }
    @Override protected boolean smallUi() { return !"normal".equals(WingConfig.get().uiSize); }
    @Override protected String backdrop() { return WingConfig.get().uiBackdrop; }

    // ---------------------------------------------------------------- layout

    @Override
    protected void layout() {
        rightW = Math.max(120, this.font.width("Cancel") + 40);
        int total = SIZE + 10 + 12 + 16 + rightW;
        pw = total + 28;
        ph = SIZE + 48 + 40;
        px = (vw - pw) / 2;
        py = (vh - ph) / 2;
        wheelX = px + 14;
        wheelY = py + 36;
        barX = wheelX + SIZE + 10;
        barY = wheelY;
        rightX = barX + 12 + 16;
        tabW = 0;                                         // wide enough for the labels in whatever font is loaded
        for (Part p : Part.values()) tabW = Math.max(tabW, this.font.width(p.label) + 18);
        tabW = Math.max(44, tabW);
        tabsX = px + pw - 12 - (tabW * 3 + 6);
        tabsY = py + 10;
    }

    private void cancel() {
        WingConfig c = WingConfig.get();
        c.customRoot = origRoot; c.customMain = origMain; c.customTip = origTip; c.colorPreset = origPreset;
        c.save();
        onClose();
    }

    // ---------------------------------------------------------------- the wheel texture

    /** Draws (or redraws, when brightness changed) the hue/saturation wheel at the current brightness. */
    private void ensureWheel() {
        if (wheel == null) {
            wheel = new DynamicTexture(() -> "Wing-Lytra colour wheel", new NativeImage(TEX, TEX, true));
            Minecraft.getInstance().getTextureManager().register(WHEEL_ID, wheel);
            wheelV = -1;
        }
        if (Math.abs(wheelV - val) < 0.002f) return;
        NativeImage img = wheel.getPixels();
        float c = (TEX - 1) / 2f, r = TEX / 2f - 1f;
        for (int y = 0; y < TEX; y++) for (int x = 0; x < TEX; x++) {
            float dx = x - c, dy = y - c, d = (float) Math.sqrt(dx * dx + dy * dy);
            float a = Math.max(0, Math.min(1, r - d + 0.5f));             // smooth edge
            if (a <= 0) { img.setPixel(x, y, 0); continue; }
            float hh = (float) (Math.atan2(dy, dx) / (2 * Math.PI));
            if (hh < 0) hh += 1;
            int rgb = WingColors.hsv(hh, Math.min(1, d / r), val);
            img.setPixel(x, y, ((int) (a * 255) << 24) | rgb);
        }
        wheel.upload();
        wheelV = val;
    }

    // ---------------------------------------------------------------- input

    private boolean onWheel(double mx, double my) {
        double cx = wheelX + SIZE / 2.0, cy = wheelY + SIZE / 2.0;
        return Math.hypot(mx - cx, my - cy) <= SIZE / 2.0 + 3;
    }

    private boolean onBar(double mx, double my) {
        return mx >= barX - 2 && mx <= barX + 14 && my >= barY - 3 && my <= barY + SIZE + 3;
    }

    private void pickWheel(double mx, double my) {
        double cx = wheelX + SIZE / 2.0, cy = wheelY + SIZE / 2.0, dx = mx - cx, dy = my - cy;
        float hh = (float) (Math.atan2(dy, dx) / (2 * Math.PI));
        hue = hh < 0 ? hh + 1 : hh;
        sat = (float) Math.min(1, Math.hypot(dx, dy) / (SIZE / 2.0));
        if (val < 0.05f) val = 1f;                 // picking a colour while fully dark would look like nothing happened
        changed();
    }

    private void pickBar(double my) {
        val = (float) Math.max(0, Math.min(1, 1 - (my - barY) / SIZE));
        changed();
    }

    private int hexY() { return wheelY + 52; }

    @Override
    protected void press(double mx, double my) {
        hexFocused = false;
        if (onWheel(mx, my)) { drag = Drag.WHEEL; pickWheel(mx, my); return; }
        if (onBar(mx, my)) { drag = Drag.BAR; pickBar(my); return; }
        for (Part p : Part.values()) {
            if (Ui.in(mx, my, tabsX + p.ordinal() * (tabW + 3), tabsY, tabW, 15)) {
                if (p != part) { WingConfig.get().save(); part = p; loadPart(); Ui.page(); }
                return;
            }
        }
        if (Ui.in(mx, my, rightX, hexY(), rightW, 18)) { hexFocused = true; return; }
        if (Ui.in(mx, my, rightX, wheelY + SIZE - 42, rightW, 18)) { Ui.click(); onClose(); return; }
        if (Ui.in(mx, my, rightX, wheelY + SIZE - 20, rightW, 18)) { Ui.click(); cancel(); }
    }

    @Override
    protected void drag(double mx, double my) {
        if (drag == Drag.WHEEL) pickWheel(mx, my);
        else if (drag == Drag.BAR) pickBar(my);
    }

    @Override
    protected void release() {
        if (drag != Drag.NONE) { drag = Drag.NONE; WingConfig.get().save(); }
    }

    @Override
    protected boolean key(KeyEvent e) {
        if (!hexFocused) return false;
        int k = e.key();
        if (k == 259) { if (!hexText.isEmpty()) hexText = hexText.substring(0, hexText.length() - 1); applyHex(); return true; }
        if (k == 257 || k == 335) { hexFocused = false; return true; }
        return false;
    }

    @Override
    protected boolean typed(CharacterEvent e) {
        if (!hexFocused) return false;
        String ch = e.codepointAsString();
        if (!ch.matches("[#0-9a-fA-F]") || hexText.length() >= 7) return true;
        hexText += ch.toUpperCase(java.util.Locale.ROOT);
        applyHex();
        return true;
    }

    private void applyHex() {
        if (!WingColors.isColor(hexText)) return;
        float[] hsv = WingColors.toHsv(WingColors.parse(hexText, 0));
        hue = hsv[0]; sat = hsv[1]; val = hsv[2];
        set(part, WingColors.hex(color()));
        WingConfig.get().save();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
        mouseX = mx; mouseY = my;
        ensureWheel();
        Ui.panel(g, px, py, pw, ph);

        g.text(this.font, part.label + " colour", px + 14, py + 14, Ui.TEXT, false);
        for (Part p : Part.values()) {
            int tx = tabsX + p.ordinal() * (tabW + 3);
            boolean sel = p == part, hov = Ui.in(mx, my, tx, tabsY, tabW, 15);
            Ui.round(g, tx, tabsY, tabW, 15, sel ? Ui.ACCENT : (hov ? Ui.CARD_HOVER : Ui.CARD));
            g.text(this.font, p.label, tx + tabW / 2 - this.font.width(p.label) / 2, tabsY + 4, sel ? Ui.ON_ACCENT : Ui.TEXT, false);
        }

        // Wheel, and a ring marker where the colour sits on it
        g.blit(RenderPipelines.GUI_TEXTURED, WHEEL_ID, wheelX, wheelY, 0, 0, SIZE, SIZE, TEX, TEX, TEX, TEX);
        int rx = wheelX + SIZE / 2 + Math.round((float) Math.cos(hue * 2 * Math.PI) * sat * SIZE / 2f);
        int ry = wheelY + SIZE / 2 + Math.round((float) Math.sin(hue * 2 * Math.PI) * sat * SIZE / 2f);
        g.outline(rx - 4, ry - 4, 9, 9, 0xFF000000);
        g.outline(rx - 3, ry - 3, 7, 7, 0xFFFFFFFF);

        // Brightness bar: full colour at the top fading to black
        for (int i = 0; i < SIZE; i++) {
            int c = WingColors.hsv(hue, sat, 1 - i / (float) (SIZE - 1));
            g.fill(barX, barY + i, barX + 12, barY + i + 1, 0xFF000000 | c);
        }
        g.outline(barX - 1, barY - 1, 14, SIZE + 2, 0x80000000);
        int by = barY + Math.round((1 - val) * (SIZE - 1));
        g.fill(barX - 3, by - 1, barX + 15, by + 2, 0xFF000000);
        g.fill(barX - 2, by, barX + 14, by + 1, 0xFFFFFFFF);

        // Before / now
        int was = WingColors.parse(switch (part) { case ROOT -> origRoot; case MAIN -> origMain; case TIP -> origTip; }, fallback(part));
        int half = (rightW - 4) / 2;
        g.text(this.font, "Before", rightX, wheelY, Ui.MUTED, false);
        g.text(this.font, "Now", rightX + half + 4, wheelY, Ui.MUTED, false);
        Ui.round(g, rightX, wheelY + 11, half, 22, 0xFF000000);
        Ui.round(g, rightX + 1, wheelY + 12, half - 2, 20, 0xFF000000 | was);
        Ui.round(g, rightX + half + 4, wheelY + 11, rightW - half - 4, 22, 0xFF000000);
        Ui.round(g, rightX + half + 5, wheelY + 12, rightW - half - 6, 20, 0xFF000000 | color());

        // Hex field
        g.text(this.font, "Hex", rightX, hexY() - 11, Ui.MUTED, false);
        boolean hh = Ui.in(mx, my, rightX, hexY(), rightW, 18);
        Ui.round(g, rightX, hexY(), rightW, 18, hexFocused ? Ui.ACCENT : (hh ? Ui.ACCENT_DIM : Ui.LINE));
        Ui.round(g, rightX + 1, hexY() + 1, rightW - 2, 16, Ui.FIELD);
        g.text(this.font, hexText, rightX + 6, hexY() + 5, WingColors.isColor(hexText) ? Ui.TEXT : Ui.DANGER, false);
        if (hexFocused && (System.currentTimeMillis() / 500) % 2 == 0) {
            int cx = rightX + 7 + this.font.width(hexText);
            g.fill(cx, hexY() + 4, cx + 1, hexY() + 14, Ui.ACCENT);
        }

        Ui.button(g, this.font, "Done", rightX, wheelY + SIZE - 42, rightW, 18, Ui.in(mx, my, rightX, wheelY + SIZE - 42, rightW, 18), true);
        Ui.button(g, this.font, "Cancel", rightX, wheelY + SIZE - 20, rightW, 18, Ui.in(mx, my, rightX, wheelY + SIZE - 20, rightW, 18), false);

        // The whole feather fade as the wings will show it (quill -> body -> tip)
        WingColors.Ramp ramp = new WingColors.Ramp();
        WingColors.fill(ramp, WingConfig.get(), 1f, false, 0);
        int fx = wheelX, fy = wheelY + SIZE + 12, fw = rightX + rightW - wheelX;
        for (int i = 0; i < fw; i++) g.fill(fx + i, fy, fx + i + 1, fy + 5, ramp.at(i / (float) (fw - 1)));
        String hint = Ui.fit(this.font, "Editing " + part.hint + ". Drag on the wheel and the bar.", pw - 24);
        g.text(this.font, hint, px + pw / 2 - this.font.width(hint) / 2, fy + 12, Ui.MUTED, false);
    }

    @Override
    public void onClose() {
        WingConfig.get().save();
        parent.refresh();
        this.minecraft.gui.setScreen(parent);
    }
}
