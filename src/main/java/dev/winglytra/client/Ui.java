package dev.winglytra.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Wing-Lytra's own look: frosted, see-through navy glass with a soft gloss, a frost-blue accent, rounded corners,
 * flat controls, little pixel icons and quiet UI sounds.
 */
final class Ui {
    private Ui() {}

    // ---------------------------------------------------------------- palette (ARGB, translucent = glass)
    static final int PANEL = 0xB80C1322;
    static final int PANEL_EDGE = 0x60A8CCF0;
    static final int SIDEBAR = 0x7008101E;
    static final int CARD = 0x52203050;
    static final int CARD_HOVER = 0x8030466E;
    static final int FIELD = 0x80070C18;
    static final int LINE = 0x38FFFFFF;
    static final int GLOSS = 0x16FFFFFF;
    static final int ACCENT = 0xFF8EC6F0;
    static final int ACCENT_DIM = 0x904C82BA;
    static final int TEXT = 0xFFF0F6FF;
    static final int MUTED = 0xFF95A6C4;
    static final int OFF = 0xA0404E6A;
    static final int DANGER = 0xFFF09A9A;
    static final int GOOD = 0xFFAEE8C0;
    static final int ON_ACCENT = 0xFF0A1424;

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

    /** Glass card: translucent fill, a hairline border and a soft gloss along the top. */
    static void glass(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
        round(g, x, y, w, h, border);
        round(g, x + 1, y + 1, w - 2, h - 2, fill);
        g.fillGradient(x + 2, y + 1, x + w - 2, y + Math.max(3, h / 2), GLOSS, 0x00FFFFFF);
    }

    /** A pill button. */
    static void button(GuiGraphicsExtractor g, Font f, String label, int x, int y, int w, int h, boolean hover, boolean primary) {
        if (primary) {
            round(g, x, y, w, h, hover ? 0xFFA9D6F6 : ACCENT);
            g.fillGradient(x + 2, y + 1, x + w - 2, y + h / 2, 0x40FFFFFF, 0x00FFFFFF);
        } else glass(g, x, y, w, h, hover ? CARD_HOVER : CARD, hover ? ACCENT_DIM : LINE);
        String t = fit(f, label, w - 8);
        g.text(f, t, x + w / 2 - f.width(t) / 2, y + (h - 8) / 2, primary ? ON_ACCENT : TEXT, false);
    }

    /** On/off switch, 22x12. */
    static void toggle(GuiGraphicsExtractor g, int x, int y, boolean on) {
        round(g, x, y, 22, 12, on ? ACCENT : OFF);
        round(g, on ? x + 12 : x + 2, y + 2, 8, 8, on ? ON_ACCENT : 0xFFC4CEE2);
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

    // ---------------------------------------------------------------- sounds

    private static void play(SoundEvent e, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, volume));
    }

    static void click() { play(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 0.45f); }
    static void page() { play(SoundEvents.UI_BUTTON_CLICK.value(), 1.35f, 0.35f); }
    static void toggleSound(boolean on) { play(SoundEvents.UI_BUTTON_CLICK.value(), on ? 1.3f : 0.8f, 0.45f); }
    static void tick() { play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.9f, 0.18f); }
    static void chime() { play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.3f, 0.7f); }
}
