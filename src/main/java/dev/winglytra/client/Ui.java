package dev.winglytra.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Wing-Lytra's own look for its screens: a dark navy glass panel with a frost-blue accent, rounded corners and flat
 * controls (switches, sliders, segmented pickers, cards) instead of stacked Minecraft buttons.
 */
final class Ui {
    private Ui() {}

    // Palette
    static final int SHADE = 0x99000000;          // dims the game behind the panel
    static final int PANEL = 0xF20E1424;
    static final int SIDEBAR = 0xFF0A0F1C;
    static final int CARD = 0xFF141D31;
    static final int CARD_HOVER = 0xFF1B2741;
    static final int LINE = 0xFF27344F;
    static final int ACCENT = 0xFF7FB8E6;
    static final int ACCENT_DIM = 0xFF2C4C72;
    static final int TEXT = 0xFFEAF1FB;
    static final int MUTED = 0xFF8A97B4;
    static final int OFF = 0xFF3A465F;
    static final int DANGER = 0xFFE88A8A;
    static final int GOOD = 0xFFA6E3B8;

    /** Rectangle with 2px rounded corners. */
    static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        if (w <= 4 || h <= 4) { g.fill(x, y, x + w, y + h, c); return; }
        g.fill(x + 2, y, x + w - 2, y + h, c);
        g.fill(x + 1, y + 1, x + 2, y + h - 1, c);
        g.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, c);
        g.fill(x, y + 2, x + 1, y + h - 2, c);
        g.fill(x + w - 1, y + 2, x + w, y + h - 2, c);
    }

    /** Rounded rectangle with a 1px border. */
    static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
        round(g, x, y, w, h, border);
        round(g, x + 1, y + 1, w - 2, h - 2, fill);
    }

    /** A flat pill button; returns nothing, hit-testing is done by the screen. */
    static void button(GuiGraphicsExtractor g, Font f, String label, int x, int y, int w, int h, boolean hover, boolean primary) {
        int fill = primary ? (hover ? 0xFF94C8EE : ACCENT) : (hover ? CARD_HOVER : CARD);
        box(g, x, y, w, h, fill, primary ? ACCENT : (hover ? ACCENT_DIM : LINE));
        int tc = primary ? 0xFF0A1424 : TEXT;
        g.text(f, label, x + w / 2 - f.width(label) / 2, y + (h - 8) / 2, tc, false);
    }

    /** On/off switch, 22x12. */
    static void toggle(GuiGraphicsExtractor g, int x, int y, boolean on) {
        round(g, x, y, 22, 12, on ? ACCENT : OFF);
        int kx = on ? x + 12 : x + 2;
        round(g, kx, y + 2, 8, 8, on ? 0xFF0A1424 : 0xFFB8C2D8);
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
}
