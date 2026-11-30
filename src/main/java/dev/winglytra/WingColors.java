package dev.winglytra;

import java.util.Locale;

/**
 * Wing colour presets. Pure Java (no Minecraft classes) so the offline preview uses the exact same colours.
 *
 * Every coloured preset is three colours that tint the neutral grey feather texture:
 *   root - the quill end of every feather, and the small shoulder feathers
 *   main - the body of the feathers
 *   tip  - the ends of the outer feathers
 * Silver and Charcoal are the two hand-made textures, drawn untinted.
 */
public final class WingColors {
    private WingColors() {}

    public enum Texture { LIGHT, ORIGINAL, TINT }

    public record Preset(String id, String name, Texture texture, int root, int main, int tip) {}

    public static final Preset[] PRESETS = {
            new Preset("silver",    "Silver",        Texture.LIGHT,    0xFFFFFF, 0xFFFFFF, 0xFFFFFF),
            new Preset("charcoal",  "Charcoal",      Texture.ORIGINAL, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF),
            new Preset("galaxy",    "Galaxy",        Texture.TINT,     0x3A1470, 0xA77CFF, 0xF4C8FF),
            new Preset("amethyst",  "Amethyst",      Texture.TINT,     0x4A1F7A, 0xC9A6FF, 0xF3EAFF),
            new Preset("celestial", "Celestial Gold", Texture.TINT,    0x8A5200, 0xFFD36B, 0xFFF7DE),
            new Preset("frost",     "Frost",         Texture.TINT,     0x1F5C99, 0xA9DDFF, 0xF4FCFF),
            new Preset("ember",     "Ember",         Texture.TINT,     0x7A1400, 0xFF7A33, 0xFFE08A),
            new Preset("rose",      "Rose",          Texture.TINT,     0x8A2050, 0xFFA3C9, 0xFFEEF5),
            new Preset("emerald",   "Emerald",       Texture.TINT,     0x0B5A36, 0x5FE8A4, 0xDDFFEE),
            new Preset("midnight",  "Midnight",      Texture.TINT,     0x1A1A33, 0x4A5378, 0xB4BCEB),
            new Preset("blood",     "Crimson",       Texture.TINT,     0x4A0008, 0xC81E32, 0xFF9AA2),
            new Preset("phoenix",   "Phoenix",       Texture.TINT,     0xB31A00, 0xFFA21F, 0xFFF3A8),
            new Preset("ocean",     "Ocean",         Texture.TINT,     0x003A5C, 0x1FB5C9, 0xC8FFF6),
            new Preset("rainbow",   "Rainbow (animated)", Texture.TINT, 0, 0, 0),
            new Preset("custom",    "Custom",        Texture.TINT,     0, 0, 0),
    };

    public static Preset preset(String id) {
        if (id != null) for (Preset p : PRESETS) if (p.id().equalsIgnoreCase(id)) return p;
        return PRESETS[0];
    }

    public static Preset next(String id, int dir) {
        int i = 0;
        for (int k = 0; k < PRESETS.length; k++) if (PRESETS[k].id().equalsIgnoreCase(id)) i = k;
        return PRESETS[Math.floorMod(i + dir, PRESETS.length)];
    }

    // ---------------------------------------------------------------- per-frame colour ramp

    /** The three colours for one feather this frame, as 0xRRGGBB. */
    public static final class Ramp {
        public int root, main, tip;
        public float outer;      // 0 = feather next to the spine, 1 = outermost: how much tip colour it gets
        public boolean flat;     // untinted texture: every vertex white

        /** Colour at a point along the feather: f = 0 at the quill, 1 at the tip. Returns opaque ARGB. */
        public int at(float f) {
            if (flat) return 0xFFFFFFFF;
            int c;
            if (f < 0.35f) c = lerp(root, main, smooth(f / 0.35f));
            else c = lerp(main, tip, smooth((f - 0.35f) / 0.65f) * (0.25f + 0.75f * outer));
            return 0xFF000000 | c;
        }
    }

    /**
     * Fills the ramp for one feather.
     * @param t        feather position along the wing, 0 (spine) .. 1 (tip)
     * @param rootOnly the little shoulder feathers: just the root colour, slightly lifted
     * @param time     animation clock in ticks (rainbow and shimmer)
     */
    public static void fill(Ramp r, WingConfig cfg, float t, boolean rootOnly, float time) {
        Preset p = preset(cfg.colorPreset);
        r.flat = p.texture() != Texture.TINT;
        r.outer = t;
        if (r.flat) return;
        int root, main, tip;
        if (p.id().equals("rainbow")) {
            float hue = time * 0.004f + t * 0.35f;
            root = hsv(hue + 0.05f, 0.85f, 0.45f);
            main = hsv(hue, 0.55f, 1f);
            tip = hsv(hue - 0.08f, 0.25f, 1f);
        } else if (p.id().equals("custom")) {
            root = parse(cfg.customRoot, 0x3A1470);
            main = parse(cfg.customMain, 0xA77CFF);
            tip = parse(cfg.customTip, 0xF4C8FF);
        } else {
            root = p.root(); main = p.main(); tip = p.tip();
        }
        if (cfg.shimmer) {
            // A soft band of light that travels out along the wing every few seconds.
            float wave = (float) Math.sin(time * 0.08f - t * 5f);
            float k = 0.88f + 0.12f * wave;
            main = scale(main, k);
            tip = scale(tip, 0.9f + 0.1f * wave);
        }
        if (rootOnly) { main = lerp(root, main, 0.35f); tip = main; }
        r.root = root; r.main = main; r.tip = tip;
    }

    // ---------------------------------------------------------------- colour maths

    /** "#A77CFF", "a77cff" or "0xA77CFF" -> 0xA77CFF; returns fallback when it is not a colour. */
    public static int parse(String s, int fallback) {
        if (s == null) return fallback;
        String h = s.trim().toLowerCase(Locale.ROOT);
        if (h.startsWith("#")) h = h.substring(1);
        else if (h.startsWith("0x")) h = h.substring(2);
        if (h.length() == 3) h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
        if (h.length() != 6) return fallback;
        try { return Integer.parseInt(h, 16); } catch (NumberFormatException e) { return fallback; }
    }

    public static boolean isColor(String s) { return parse(s, -1) != -1; }

    public static String hex(int rgb) { return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF); }

    static int lerp(int a, int b, float k) {
        k = Math.max(0, Math.min(1, k));
        int r = Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * k);
        int g = Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * k);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * k);
        return (r << 16) | (g << 8) | bl;
    }

    static int scale(int c, float k) {
        int r = Math.min(255, Math.round(((c >> 16) & 255) * k));
        int g = Math.min(255, Math.round(((c >> 8) & 255) * k));
        int b = Math.min(255, Math.round((c & 255) * k));
        return (r << 16) | (g << 8) | b;
    }

    static float smooth(float x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }

    /** 0xRRGGBB -> {hue 0..1, saturation 0..1, value 0..1}. */
    public static float[] toHsv(int rgb) {
        float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h = 0;
        if (d > 0) {
            if (max == r) h = ((g - b) / d) % 6f;
            else if (max == g) h = (b - r) / d + 2f;
            else h = (r - g) / d + 4f;
            h /= 6f;
            if (h < 0) h += 1f;
        }
        return new float[]{h, max == 0 ? 0 : d / max, max};
    }

    /** Hue in turns (0..1), saturation and value 0..1 -> 0xRRGGBB. */
    public static int hsv(float h, float s, float v) {
        h = (h - (float) Math.floor(h)) * 6f;
        int i = (int) h;
        float f = h - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
        float r, g, b;
        switch (i) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
    }
}
