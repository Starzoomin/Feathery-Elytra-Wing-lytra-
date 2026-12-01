package dev.winglytra;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** config/wing-lytra.json */
public final class WingConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile WingConfig instance;

    /** Master switch for the wings (visuals and flight). */
    public boolean enabled = true;
    /** Account UUIDs allowed to have wings. Empty = the first account that launches the game claims them. */
    public List<String> owners = new ArrayList<>();
    /** Advanced: let the owner glide and show wings with NO elytra equipped (singleplayer / own LAN only). Off by default. */
    public boolean glideWithoutElytra = false;
    /** Hide your cape while the wings are out (like a real elytra does). */
    public boolean hideCapeWithWings = true;
    /** Old setting, kept only so existing configs migrate: true = charcoal. Replaced by {@link #colorPreset}. */
    public Boolean originalFeatherColors = null;
    /** Multiplier for how lively the idle animation is (0 = still, 1 = default, 2 = very fidgety). */
    public float idleLiveliness = 1.0f;
    /** Multiplier for how strongly the wings beat while flying (0 = pure glide, 1 = default). */
    public float flapStrength = 1.0f;

    // ---- Colours (see WingColors for the presets)
    /** silver, charcoal, galaxy, amethyst, celestial, frost, ember, rose, emerald, midnight, blood, phoenix, ocean, rainbow, custom */
    public String colorPreset = "silver";
    /** Custom colours (hex), used by the "custom" preset: quill ends, feather bodies, outer tips. */
    public String customRoot = "#3A1470";
    public String customMain = "#A77CFF";
    public String customTip = "#F4C8FF";
    /** A soft band of light that travels out along the wings. */
    public boolean shimmer = false;

    // ---- Shape
    /** Overall wing size (0.75 .. 1.5). */
    public float wingSize = 1.0f;
    /** Feather thickness (0.5 = slim, 1 = default, 2 = chunky). */
    public float featherThickness = 1.0f;
    /** How the wings rest when standing: folded, relaxed, proud. */
    public String idlePose = "folded";
    /** How many feathers show while folded: light, normal, full. */
    public String featherDensity = "normal";

    // ---- Skin with wings
    /** A PNG in config/wing-lytra/skins/ worn instead of your skin while the wings are out. Empty = keep your skin. */
    public String wingSkin = "";
    /** Arm style for that skin: same (as your normal skin), wide, slim. */
    public String wingSkinArms = "same";

    // ---- The settings screen itself (Looks page)
    /** UI colour: frost, rose, mint, amber, lavender, coral, mono, wings (match the wings) or theme (match Frost Themes). */
    public String uiAccent = "frost";
    /** glass (see-through), solid or clear (very see-through). */
    public String uiStyle = "glass";
    /** Behind the panel: clear (the game shows through), dim, or blur. */
    public String uiBackdrop = "clear";
    /** small (one GUI step smaller) or normal. */
    public String uiSize = "small";
    public boolean uiSounds = true;
    /** Sound set: crystal, frost, bubbly, pling, soft or classic. */
    public String uiSoundSet = "crystal";
    public float uiVolume = 1.0f;
    /** Smooth scrolling, sliding pages and switches. */
    public boolean uiAnimations = true;

    /** Your own named looks, saved from the "My presets" screen. */
    public List<Look> savedLooks = new ArrayList<>();

    /** Everything about how the wings look and move, under a name. */
    public static final class Look {
        public String name;
        public String colorPreset, customRoot, customMain, customTip, idlePose, featherDensity;
        public String wingSkin, wingSkinArms;
        public boolean shimmer;
        public float wingSize, featherThickness, idleLiveliness, flapStrength;

        public static Look from(WingConfig c, String name) {
            Look l = new Look();
            l.name = name;
            l.colorPreset = c.colorPreset; l.customRoot = c.customRoot; l.customMain = c.customMain; l.customTip = c.customTip;
            l.idlePose = c.idlePose; l.featherDensity = c.featherDensity; l.shimmer = c.shimmer;
            l.wingSize = c.wingSize; l.featherThickness = c.featherThickness;
            l.idleLiveliness = c.idleLiveliness; l.flapStrength = c.flapStrength;
            l.wingSkin = c.wingSkin; l.wingSkinArms = c.wingSkinArms;
            return l;
        }

        public void applyTo(WingConfig c) {
            WingConfig d = new WingConfig();
            c.colorPreset = or(colorPreset, d.colorPreset);
            c.customRoot = or(customRoot, d.customRoot);
            c.customMain = or(customMain, d.customMain);
            c.customTip = or(customTip, d.customTip);
            c.idlePose = or(idlePose, d.idlePose);
            c.featherDensity = or(featherDensity, d.featherDensity);
            c.shimmer = shimmer;
            c.wingSize = Math.max(0.75f, Math.min(1.5f, wingSize == 0 ? 1 : wingSize));
            c.featherThickness = Math.max(0.5f, Math.min(2f, featherThickness == 0 ? 1 : featherThickness));
            c.idleLiveliness = Math.max(0f, Math.min(2f, idleLiveliness));
            c.flapStrength = Math.max(0f, Math.min(2f, flapStrength));
            // Presets saved before skins existed have no skin: keep whatever is chosen now.
            if (wingSkin != null) c.wingSkin = wingSkin;
            if (wingSkinArms != null) c.wingSkinArms = wingSkinArms;
        }

        private static String or(String a, String b) { return a == null ? b : a; }
    }

    /** Puts every look and motion setting back to default (keeps the skin choice, saved looks, owners and the on/off switches). */
    public void resetLook() {
        String skin = wingSkin, arms = wingSkinArms;          // your skin choice survives a reset
        Look.from(new WingConfig(), "default").applyTo(this);
        wingSkin = skin;
        wingSkinArms = arms;
    }

    /** Saves the current look under a name, replacing a saved look with the same name. */
    public void saveLook(String name) {
        savedLooks.removeIf(l -> l.name != null && l.name.equalsIgnoreCase(name));
        savedLooks.add(Look.from(this, name));
        save();
    }

    private transient Path path;

    public static WingConfig get() {
        WingConfig c = instance;
        if (c == null) {
            synchronized (WingConfig.class) {
                if (instance == null) instance = load();
                c = instance;
            }
        }
        return c;
    }

    public boolean isOwner(UUID id) {
        if (id == null) return false;
        String s = id.toString().toLowerCase(Locale.ROOT);
        for (String o : owners) if (o != null && o.trim().toLowerCase(Locale.ROOT).equals(s)) return true;
        return false;
    }

    private static WingConfig load() {
        Path p = FabricLoader.getInstance().getConfigDir().resolve("wing-lytra.json");
        WingConfig cfg = null;
        if (Files.exists(p)) {
            try (Reader r = Files.newBufferedReader(p)) {
                cfg = GSON.fromJson(r, WingConfig.class);
            } catch (Exception e) {
                WingLytra.LOG.warn("Could not read {}, using defaults", p, e);
            }
        }
        if (cfg == null) cfg = new WingConfig();
        if (cfg.owners == null) cfg.owners = new ArrayList<>();
        if (cfg.originalFeatherColors != null) {                 // migrate the old silver/charcoal toggle
            if (cfg.originalFeatherColors) cfg.colorPreset = "charcoal";
            cfg.originalFeatherColors = null;
        }
        if (cfg.colorPreset == null) cfg.colorPreset = "silver";
        if (cfg.savedLooks == null) cfg.savedLooks = new ArrayList<>();
        cfg.savedLooks.removeIf(l -> l == null || l.name == null || l.name.isBlank());
        if (cfg.idlePose == null) cfg.idlePose = "folded";
        if (cfg.featherDensity == null) cfg.featherDensity = "normal";
        if (cfg.wingSkin == null) cfg.wingSkin = "";
        if (cfg.wingSkinArms == null) cfg.wingSkinArms = "same";
        cfg.wingSize = Math.max(0.75f, Math.min(1.5f, cfg.wingSize == 0 ? 1 : cfg.wingSize));
        cfg.featherThickness = Math.max(0.5f, Math.min(2f, cfg.featherThickness == 0 ? 1 : cfg.featherThickness));
        cfg.path = p;
        cfg.save();
        return cfg;
    }

    public synchronized void save() {
        if (path == null) return;
        try {
            Files.createDirectories(path.getParent());
            try (Writer w = Files.newBufferedWriter(path)) { GSON.toJson(this, w); }
        } catch (Exception e) {
            WingLytra.LOG.warn("Could not save {}", path, e);
        }
    }
}
