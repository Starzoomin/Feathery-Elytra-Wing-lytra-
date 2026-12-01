package dev.winglytra.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.awt.Color;

/**
 * The look of the settings screens: tinted panels in a chosen UI colour (glass, solid or clear), rounded corners,
 * flat controls, little pixel icons and quiet UI sounds. Screens call {@link #apply} each frame with the colour and
 * style from the Looks page; every colour below is derived from those two, so nothing is stuck on one hue.
 */
final class Ui {
    private Ui() {}

    // ---------------------------------------------------------------- palette (set by apply)
    static int PANEL, PANEL_EDGE, SIDEBAR, CARD, CARD_HOVER, FIELD, SELECTED, ACCENT, ACCENT_DIM, MUTED, OFF, ON_ACCENT, FADE, GLOSS;
    static final int LINE = 0x38FFFFFF;
    static final int TEXT = 0xFFF2F6FC;
    static final int DANGER = 0xFFF09A9A;
    static final int GOOD = 0xFFAEE8C0;

    static boolean sounds = true, animations = true;
    static float volume = 1f;

    /** The UI colours on the Looks page: {id, name, rgb}. "wings" and "theme" are resolved by each mod. */
    static final String[][] ACCENTS = {
            {"frost", "Frost", "8EC6F0"}, {"rose", "Rose", "F4A0BC"}, {"mint", "Mint", "8EE0B8"}, {"amber", "Amber", "F2C46A"},
            {"lavender", "Lavender", "B9A0F2"}, {"coral", "Coral", "F59A7A"}, {"mono", "Mono", "D6DCE6"}};
    static final String[] STYLES = {"glass", "solid", "clear"};
    static final String[] SIZES = {"small", "normal"};

    static int accentOf(String id) {
        for (String[] a : ACCENTS) if (a[0].equals(id)) return Integer.parseInt(a[2], 16);
        return 0x8EC6F0;
    }

    private static int hsb(float h, float s, float b) { return Color.HSBtoRGB(h, Math.max(0, Math.min(1, s)), Math.max(0, Math.min(1, b))) & 0xFFFFFF; }

    /** Derives the whole palette from one colour (0xRRGGBB) and a style (glass / solid / clear). */
    static void apply(int accent, String style, boolean sounds, float volume, boolean animations) {
        Ui.sounds = sounds; Ui.volume = volume; Ui.animations = animations;
        float[] c = Color.RGBtoHSB((accent >> 16) & 255, (accent >> 8) & 255, accent & 255, null);
        float h = c[0], s = c[1], ts = Math.min(s, 0.6f);
        boolean solid = "solid".equals(style), clear = "clear".equals(style);
        int aPanel = solid ? 0xF4 : clear ? 0x70 : 0xB8, aSide = solid ? 0xFF : clear ? 0x40 : 0x70;
        int aCard = solid ? 0xFF : clear ? 0x3A : 0x52, aHover = solid ? 0xFF : clear ? 0x62 : 0x80, aField = solid ? 0xFF : clear ? 0x60 : 0x80;
        PANEL = aPanel << 24 | hsb(h, ts * 0.55f, 0.12f);
        SIDEBAR = aSide << 24 | hsb(h, ts * 0.6f, solid ? 0.09f : 0.05f);
        CARD = aCard << 24 | hsb(h, ts * 0.5f, solid ? 0.19f : 0.24f);
        CARD_HOVER = aHover << 24 | hsb(h, ts * 0.55f, solid ? 0.26f : 0.34f);
        FIELD = aField << 24 | hsb(h, ts * 0.5f, 0.05f);
        FADE = hsb(h, ts * 0.55f, 0.12f);
        GLOSS = (solid ? 0x0A : clear ? 0x12 : 0x16) << 24 | 0xFFFFFF;
        PANEL_EDGE = 0x60 << 24 | accent;
        ACCENT = 0xFF000000 | accent;
        ACCENT_DIM = 0x90 << 24 | hsb(h, s * 0.6f, 0.55f);
        SELECTED = 0x70 << 24 | hsb(h, s * 0.6f, 0.5f);
        MUTED = 0xFF000000 | hsb(h, ts * 0.25f, 0.76f);
        OFF = 0xA0 << 24 | hsb(h, ts * 0.3f, 0.32f);
        float lum = (0.3f * ((accent >> 16) & 255) + 0.59f * ((accent >> 8) & 255) + 0.11f * (accent & 255)) / 255f;
        ON_ACCENT = lum > 0.55f ? 0xFF000000 | hsb(h, 0.5f, 0.1f) : 0xFFFFFFFF;
    }

    static { apply(0x8EC6F0, "glass", true, 1f, true); }

    // ---------------------------------------------------------------- shapes

    /** Rectangle with 2px rounded corners. */
    static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        if (w <= 4 || h <= 4) { g.fill(x, y, x + w, y + h, c); return; }
        g.fill(x + 2, y, x + w - 2, y + h, c);
        g.fill(x + 1, y + 1, x + 2, y + h - 1, c);
        g.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, c);
        g.fill(x, y + 2, x + 1, y + h - 2, c);
        g.fill(x + w - 1, y + 2, x + w, y + h - 2, c);
    }

    /** A card: fill, a hairline border and a soft gloss along the top. */
    static void glass(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
        round(g, x, y, w, h, border);
        round(g, x + 1, y + 1, w - 2, h - 2, fill);
        g.fillGradient(x + 2, y + 1, x + w - 2, y + Math.max(3, h / 2), GLOSS, 0x00FFFFFF);
    }

    /** The main panel with its edge and a gloss across the top third. */
    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        round(g, x - 1, y - 1, w + 2, h + 2, PANEL_EDGE);
        round(g, x, y, w, h, PANEL);
        g.fillGradient(x + 2, y + 1, x + w - 2, y + h / 3, GLOSS, 0x00FFFFFF);
    }

    /** A pill button. */
    static void button(GuiGraphicsExtractor g, Font f, String label, int x, int y, int w, int h, boolean hover, boolean primary) {
        if (primary) {
            round(g, x, y, w, h, ACCENT);
            if (hover) round(g, x, y, w, h, 0x30FFFFFF);
            g.fillGradient(x + 2, y + 1, x + w - 2, y + h / 2, 0x40FFFFFF, 0x00FFFFFF);
        } else glass(g, x, y, w, h, hover ? CARD_HOVER : CARD, hover ? ACCENT_DIM : LINE);
        String t = fit(f, label, w - 8);
        g.text(f, t, x + w / 2 - f.width(t) / 2, y + (h - 8) / 2, primary ? ON_ACCENT : TEXT, false);
    }

    /** On/off switch, 22x12; t = knob position 0 (off) .. 1 (on), for the slide animation. */
    static void toggle(GuiGraphicsExtractor g, int x, int y, float t) {
        round(g, x, y, 22, 12, t >= 0.5f ? ACCENT : OFF);
        round(g, x + 2 + Math.round(10 * t), y + 2, 8, 8, t >= 0.5f ? ON_ACCENT : 0xFFC4CEE2);
    }

    static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Cuts text to fit a width, ending in "..". */
    static String fit(Font f, String s, int w) {
        if (f.width(s) <= w) return s;
        while (s.length() > 1 && f.width(s + "..") > w) s = s.substring(0, s.length() - 1);
        return s + "..";
    }

    /** Moves an animated value toward its target; snaps when animations are off. */
    static float approach(float v, float target, float dt, float speed) {
        if (!animations) return target;
        v += (target - v) * Math.min(1f, dt * speed);
        return Math.abs(target - v) < 0.002f ? target : v;
    }

    static float ease(float t) { t = Math.max(0, Math.min(1, t)); return 1 - (1 - t) * (1 - t) * (1 - t); }

    // ---------------------------------------------------------------- pixel icons (12x12)

    /** Draws a 12x12 icon. X = main colour, a = accent, w = white, r/y/g/b = paint dots, '.' = empty. */
    static void icon(GuiGraphicsExtractor g, String[] rows, int x, int y, int main, int accent) {
        for (int j = 0; j < rows.length; j++) for (int i = 0; i < rows[j].length(); i++) {
            int c = switch (rows[j].charAt(i)) {
                case 'X' -> main; case 'a' -> accent; case 'w' -> 0xFFFFFFFF;
                case 'r' -> 0xFFF07A8A; case 'y' -> 0xFFF2D66A; case 'g' -> 0xFF8EE0A4; case 'b' -> 0xFF8EC6F0;
                default -> 0;
            };
            if (c != 0) g.fill(x + i, y + j, x + i + 1, y + j + 1, c);
        }
    }

    static final String[] ICON_COLOURS = {          // painter's palette
            "...XXXXX....", ".XXXXXXXXX..", "XXrXXXXbXXX.", "XXXXXXXXXXX.", "XyXXXX..XXXX", "XXXXX....XXX",
            "XXXXX....XX.", "XgXXXX..XX..", "XXXXXXXXX...", ".XXXaXXXX...", "..XXXXXX....", "............"};
    static final String[] ICON_FEATHER = {
            "..........aa", ".........aXa", "........aXXa", ".......aXXa.", "......aXXa..", ".....aXXa...",
            "....aXXa....", "...aXXa.....", "...aXa......", "..aa........", ".a..........", "a..........."};
    static final String[] ICON_SKIN = {             // a little player: head, body, arms
            "....XXXX....", "....XwXw....", "....XXXX....", "....XXXX....", "..aaaaaaaa..", "..aaaaaaaa..",
            "..aaaaaaaa..", "..XaaaaaaX..", "....aaaa....", "....aa.aa...", "....aa.aa...", "....XX.XX..."};
    static final String[] ICON_BOOK = {             // book with a bookmark
            "..XXXXXXXX..", ".XwwwwwwwX..", ".XwaaaaawX..", ".XwwwwwwwX..", ".XwaaaawwX..", ".XwwwwwwwX..",
            ".XwaaaaawX..", ".XwwwwwwwX..", ".XXXXXXXXX..", ".......aa...", ".......aa...", ".......a...."};
    static final String[] ICON_LOOKS = {            // sparkles: the interface's own look
            ".....a......", ".....a......", "....aXa.....", ".aaaXwXaaa..", "....aXa.....", ".....a......",
            ".....a....X.", ".........XwX", "..X.......X.", ".XwX........", "..X.........", "............"};

    // ---------------------------------------------------------------- sounds

    private static void play(SoundEvent e, float pitch, float vol) {
        if (!sounds || volume <= 0.01f) return;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, vol * volume));
    }

    static void click() { play(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 0.45f); }
    static void page() { play(SoundEvents.UI_BUTTON_CLICK.value(), 1.35f, 0.35f); }
    static void toggleSound(boolean on) { play(SoundEvents.UI_BUTTON_CLICK.value(), on ? 1.3f : 0.8f, 0.45f); }
    static void tick() { play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.9f, 0.18f); }
    static void chime() { play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.3f, 0.7f); }
}
