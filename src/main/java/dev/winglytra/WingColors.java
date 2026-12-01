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
            new Preset("theme",     "Match Frost Themes", Texture.TINT, 0, 0, 0),
            new Preset("rainbow",   "Rainbow (animated)", Texture.TINT, 0, 0, 0),
            new Preset("custom",    "Custom",        Texture.TINT,     0, 0, 0),
    };

    // ---------------------------------------------------------------- "Match Frost Themes"

    /**
     * Wing colours for every Frost Themes theme: {root, main, tip}, taken from that theme's own colour ramp
     * (4th, 6th and 8th of its 8 colours), so the wings sit in the same palette as the UI.
     */
    public static final java.util.Map<String, int[]> THEME_COLORS = java.util.Map.ofEntries(
            java.util.Map.entry("fire",      new int[]{0x6E120A, 0xE04818, 0xFFE2A0}),
            java.util.Map.entry("redstone",  new int[]{0x5E0A08, 0xD82A10, 0xFFC0A8}),
            java.util.Map.entry("crimson",   new int[]{0x60122C, 0xC82A4C, 0xFFC8D2}),
            java.util.Map.entry("lava",      new int[]{0x4E3020, 0xD8620E, 0xFFE6A0}),
            java.util.Map.entry("sunset",    new int[]{0x6E2430, 0xE0662A, 0xFFE2A0}),
            java.util.Map.entry("autumn",    new int[]{0x5E3410, 0xC8661A, 0xFFD890}),
            java.util.Map.entry("honey",     new int[]{0x6A4508, 0xD89C14, 0xFFF2B0}),
            java.util.Map.entry("sunlight",  new int[]{0x6E5810, 0xD8B828, 0xFFFBD0}),
            java.util.Map.entry("lightning", new int[]{0x363C52, 0xFFE040, 0xFFFBD0}),
            java.util.Map.entry("forest",    new int[]{0x1A4E24, 0x46A048, 0xD4F5A6}),
            java.util.Map.entry("emerald",   new int[]{0x10522C, 0x22B058, 0xD0FFE0}),
            java.util.Map.entry("slime",     new int[]{0x2E5C12, 0x72C02A, 0xE8FFC0}),
            java.util.Map.entry("tide",      new int[]{0x164E66, 0x3898BE, 0xE0F6FF}),
            java.util.Map.entry("frost",     new int[]{0x2F4F78, 0x78A9D3, 0xF2F9FF}),
            java.util.Map.entry("sky",       new int[]{0x285078, 0x5C98C8, 0xEEF8FF}),
            java.util.Map.entry("ocean",     new int[]{0x1A266C, 0x4460D0, 0xD0E0FF}),
            java.util.Map.entry("midnight",  new int[]{0x141C46, 0x3A4E90, 0xE0E8FF}),
            java.util.Map.entry("ender",     new int[]{0x2A143E, 0x6A3696, 0xEAD0FF}),
            java.util.Map.entry("galaxy",    new int[]{0x2C205C, 0x5B47C2, 0xEEE6FF}),
            java.util.Map.entry("amethyst",  new int[]{0x46226A, 0x8C50C0, 0xF2E2FF}),
            java.util.Map.entry("enchanted", new int[]{0x441C66, 0x8E46C6, 0xFBE6FF}));

    /** Used when Frost Themes is off or not installed: soft silver. */
    static final int[] NO_THEME = {0x5A5A6E, 0xD8D8E4, 0xFFFFFF};

    /** Which Frost Themes theme is on right now (an id like "frost"), or null. Set by the client; stays null offline. */
    public static java.util.function.Supplier<String> themeSource = () -> null;

    public static String themeName(String id) {
        if (id == null || !THEME_COLORS.containsKey(id)) return "none";
        return switch (id) {
            case "ocean" -> "Deep Ocean"; case "slime" -> "Toxic Slime"; case "crimson" -> "Crimson Nether";
            default -> Character.toUpperCase(id.charAt(0)) + id.substring(1);
        };
    }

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
        } else if (p.id().equals("theme")) {
            int[] tc = THEME_COLORS.getOrDefault(themeSource.get(), NO_THEME);
            root = tc[0]; main = tc[1]; tip = tc[2];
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
