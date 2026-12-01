package dev.winglytra.client;

import dev.winglytra.WingColors;
import dev.winglytra.WingConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Wing-Lytra settings, opened from Mod Menu (Mods -> Wing-Lytra -> settings icon). Changes save and apply immediately.
 * Split into three tabs (Look, Motion, Skin & presets) with one roomy column each, so nothing is crammed together.
 */
public final class WingSettingsScreen extends Screen {
    private static final String[] POSES = {"folded", "relaxed", "proud"};
    private static final String[] DENSITIES = {"light", "normal", "full"};

    private enum Tab {
        LOOK("Look", "Colours and how the wings look"),
        MOTION("Motion", "Size, shape and how the wings move"),
        SKIN("Skin & presets", "Your skin while flying, and saved looks");
        final String label, hint;
        Tab(String label, String hint) { this.label = label; this.hint = hint; }
    }

    /** Remembered across openings (and while the colour wheel is open), so you land back where you were. */
    private static Tab tab = Tab.LOOK;

    private static final int W = 210, ROW = 20, GAP = 26;

    private final Screen parent;
    private Button presetButton;
    private Button rootBtn, mainBtn, tipBtn;
    private int x0, top, barY;
    private boolean resetArmed;

    public WingSettingsScreen(Screen parent) {
        super(Component.literal("Wing-Lytra"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        resetArmed = false;
        rootBtn = mainBtn = tipBtn = null;
        WingConfig c = WingConfig.get();
        x0 = this.width / 2 - W / 2;
        int tabsY = Math.max(30, this.height / 2 - 118);
        barY = tabsY + 26;
        top = barY + 26;

        // ---------------- tabs
        int tabW = 74, tabsX = this.width / 2 - (tabW * 3 + 8) / 2;
        for (Tab t : Tab.values()) {
            Button b = Button.builder(Component.literal(t.label), btn -> { tab = t; refresh(); })
                    .bounds(tabsX + t.ordinal() * (tabW + 4), tabsY, tabW, ROW).build();
            b.active = t != tab;                       // the open tab is shown pressed in
            addRenderableWidget(b);
        }

        int y = top;
        switch (tab) {
            case LOOK -> {
                toggle(y, "Wings", () -> c.enabled, v -> c.enabled = v);
                y += GAP;
                addRenderableWidget(Button.builder(Component.literal("<"), b -> cyclePreset(-1)).bounds(x0, y, ROW, ROW).build());
                presetButton = addRenderableWidget(Button.builder(presetLabel(), b -> cyclePreset(1)).bounds(x0 + 24, y, W - 48, ROW).build());
                addRenderableWidget(Button.builder(Component.literal(">"), b -> cyclePreset(1)).bounds(x0 + W - ROW, y, ROW, ROW).build());
                y += GAP;
                if ("custom".equals(c.colorPreset)) {
                    // Three colour buttons on one row; each opens the colour wheel on that part.
                    int bw = (W - 8) / 3;
                    rootBtn = colorButton(x0, y, bw, ColorWheelScreen.Part.ROOT);
                    mainBtn = colorButton(x0 + bw + 4, y, bw, ColorWheelScreen.Part.MAIN);
                    tipBtn = colorButton(x0 + 2 * (bw + 4), y, bw, ColorWheelScreen.Part.TIP);
                } else {
                    addRenderableWidget(Button.builder(Component.literal("Customise colours..."), b -> {
                        startCustomFromCurrent();
                        this.minecraft.gui.setScreen(new ColorWheelScreen(this, ColorWheelScreen.Part.MAIN));
                    }).bounds(x0, y, W, ROW).build());
                }
                y += GAP;
                toggle(y, "Shimmer", () -> c.shimmer, v -> c.shimmer = v);
                y += GAP;
                toggle(y, "Hide cape with wings", () -> c.hideCapeWithWings, v -> c.hideCapeWithWings = v);
            }
            case MOTION -> {
                slider(y, "Wing size", 0.75f, 1.5f, () -> c.wingSize, v -> c.wingSize = v);
                y += GAP;
                slider(y, "Feather thickness", 0.5f, 2f, () -> c.featherThickness, v -> c.featherThickness = v);
                y += GAP;
                cycle(x0, y, W, "Idle pose", POSES, () -> c.idlePose, v -> c.idlePose = v);
                y += GAP;
                cycle(x0, y, W, "Feathers when folded", DENSITIES, () -> c.featherDensity, v -> c.featherDensity = v);
                y += GAP;
                slider(y, "Idle liveliness", 0f, 2f, () -> c.idleLiveliness, v -> c.idleLiveliness = v);
                y += GAP;
                slider(y, "Flap strength", 0f, 2f, () -> c.flapStrength, v -> c.flapStrength = v);
            }
            case SKIN -> {
                addRenderableWidget(Button.builder(skinLabel(), b -> {
                    List<String> files = SkinSwap.list();
                    List<String> options = new ArrayList<>();
                    options.add("");                                     // Off
                    options.addAll(files);
                    int i = options.indexOf(c.wingSkin == null ? "" : c.wingSkin);
                    c.wingSkin = options.get((i + 1) % options.size());
                    if (files.isEmpty()) SkinSwap.error = "No skins yet: click \"Open skins folder\" and drop a 64x64 PNG in it";
                    else { SkinSwap.error = null; SkinSwap.texture(c.wingSkin); }   // load now, so problems show right away
                    save();
                    b.setMessage(skinLabel());
                }).bounds(x0, y, W, ROW).build());
                y += GAP;
                String[] arms = {"same", "wide", "slim"};
                int half = (W - 4) / 2;
                cycle(x0, y, half, "Arms", arms, () -> c.wingSkinArms, v -> c.wingSkinArms = v);
                addRenderableWidget(Button.builder(Component.literal("Open skins folder"), b -> SkinSwap.openFolder())
                        .bounds(x0 + half + 4, y, W - half - 4, ROW).build());
                y += GAP + 12;                                       // a little space between the two groups
                addRenderableWidget(Button.builder(Component.literal("My presets..."), b -> this.minecraft.gui.setScreen(new WingPresetsScreen(this)))
                        .bounds(x0, y, W, ROW).build());
                y += GAP;
                // Reset asks for a second click, so a stray click can't wipe your look.
                addRenderableWidget(Button.builder(Component.literal("Reset to default"), b -> {
                    if (!resetArmed) {
                        resetArmed = true;
                        b.setMessage(Component.literal("Click again to reset"));
                    } else {
                        resetDefaults();
                    }
                }).bounds(x0, y, W, ROW).build());
            }
        }

        // Done sits in the same place on every tab.
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(this.width / 2 - 100, top + 6 * GAP + 8, 200, ROW).build());
    }

    // ---------------------------------------------------------------- widgets

    private void toggle(int y, String name, Supplier<Boolean> get, Consumer<Boolean> set) {
        addRenderableWidget(Button.builder(label(name, get.get() ? "ON" : "OFF"), b -> {
            set.accept(!get.get());
            save();
            b.setMessage(label(name, get.get() ? "ON" : "OFF"));
        }).bounds(x0, y, W, ROW).build());
    }

    private void cycle(int x, int y, int width, String name, String[] values, Supplier<String> get, Consumer<String> set) {
        addRenderableWidget(Button.builder(label(name, nice(get.get())), b -> {
            int i = 0;
            for (int k = 0; k < values.length; k++) if (values[k].equalsIgnoreCase(get.get())) i = k;
            set.accept(values[(i + 1) % values.length]);
            save();
            b.setMessage(label(name, nice(get.get())));
        }).bounds(x, y, width, ROW).build());
    }

    private void slider(int y, String name, float min, float max, Supplier<Float> get, Consumer<Float> set) {
        double start = (get.get() - min) / (max - min);
        addRenderableWidget(new AbstractSliderButton(x0, y, W, ROW, Component.empty(), Math.max(0, Math.min(1, start))) {
            { updateMessage(); }

            private float current() {
                float v = min + (float) this.value * (max - min);
                return Math.round(v * 20f) / 20f;          // 5% steps
            }

            @Override
            protected void updateMessage() {
                setMessage(label(name, Math.round(current() * 100) + "%"));
            }

            @Override
            protected void applyValue() {
                set.accept(current());
                save();
            }
        });
    }

    /** "Root" / "Main" / "Tip" button with room for a swatch on its right; opens the colour wheel on that part. */
    private Button colorButton(int x, int y, int width, ColorWheelScreen.Part part) {
        return addRenderableWidget(Button.builder(Component.literal(part.label),
                b -> this.minecraft.gui.setScreen(new ColorWheelScreen(this, part))).bounds(x, y, width, ROW).build());
    }

    /** Switching from a preset to Custom: start from the colours the wings have right now, not from old custom ones. */
    private static void startCustomFromCurrent() {
        WingConfig c = WingConfig.get();
        WingColors.Ramp r = new WingColors.Ramp();
        WingColors.fill(r, c, 1f, false, 0);
        if (!r.flat) { c.customRoot = WingColors.hex(r.root); c.customMain = WingColors.hex(r.main); c.customTip = WingColors.hex(r.tip); }
        c.colorPreset = "custom";
        c.save();
    }

    private void cyclePreset(int dir) {
        WingConfig c = WingConfig.get();
        boolean wasCustom = "custom".equals(c.colorPreset);
        c.colorPreset = WingColors.next(c.colorPreset, dir).id();
        save();
        if (wasCustom != "custom".equals(c.colorPreset)) refresh();   // colour buttons appear / disappear
        else presetButton.setMessage(presetLabel());
    }

    private void resetDefaults() {
        WingConfig.get().resetLook();
        save();
        refresh();
    }

    /** Rebuilds the widgets so every button shows the current settings (after a reset, a preset, or a tab change). */
    void refresh() {
        this.clearWidgets();
        this.init();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        WingConfig c = WingConfig.get();
        String t = "Wing-Lytra";
        g.text(this.font, t, this.width / 2 - this.font.width(t) / 2, barY - 40, 0xFFE4DCFF);

        // Colour bar: quill -> body -> tip of an outer feather, exactly as the wings are tinted right now.
        long now = System.currentTimeMillis();
        WingColors.Ramp ramp = new WingColors.Ramp();
        WingColors.fill(ramp, c, 1f, false, (now % 1_000_000L) / 50f);
        WingColors.Preset p = WingColors.preset(c.colorPreset);
        int bw = 3 * 74 + 8, bx = this.width / 2 - bw / 2;
        for (int i = 0; i < bw; i++) {
            int col = ramp.flat ? (p.texture() == WingColors.Texture.ORIGINAL ? 0xFF45434F : 0xFFC9C6D6) : ramp.at(i / (float) (bw - 1));
            g.fill(bx + i, barY, bx + i + 1, barY + 4, col);
        }
        // What this tab is for, in one quiet line.
        g.text(this.font, tab.hint, this.width / 2 - this.font.width(tab.hint) / 2, barY + 10, 0xFF9C93C0);

        // Swatches inside the Root / Main / Tip buttons.
        swatch(g, rootBtn, c.customRoot);
        swatch(g, mainBtn, c.customMain);
        swatch(g, tipBtn, c.customTip);

        String err = SkinSwap.error;
        String hint = err != null ? err : "Put on an elytra to spread your wings. Only you see them.";
        g.text(this.font, hint, this.width / 2 - this.font.width(hint) / 2, this.height - 14, err != null ? 0xFFFF9C9C : 0xFF9C93C0);
    }

    private void swatch(GuiGraphicsExtractor g, Button b, String value) {
        if (b == null) return;
        int x = b.getX() + b.getWidth() - 16, y = b.getY() + 4;
        g.fill(x, y, x + 12, y + 12, 0xFF000000);
        g.fill(x + 1, y + 1, x + 11, y + 11, 0xFF000000 | WingColors.parse(value, 0x808080));
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parent);
    }

    private static void save() { WingConfig.get().save(); }
    private static Component label(String name, String value) { return Component.literal(name + ": " + value); }
    private static Component skinLabel() {
        String s = WingConfig.get().wingSkin;
        if (s == null || s.isBlank()) return Component.literal("Skin with wings: Off");
        String n = s.toLowerCase(java.util.Locale.ROOT).endsWith(".png") ? s.substring(0, s.length() - 4) : s;
        if (n.length() > 18) n = n.substring(0, 17) + "..";
        return Component.literal("Skin with wings: " + n);
    }

    private static Component presetLabel() {
        WingColors.Preset p = WingColors.preset(WingConfig.get().colorPreset);
        if (p.id().equals("theme")) return Component.literal("Theme: " + WingColors.themeName(WingColors.themeSource.get()));
        return Component.literal(p.name());
    }

    private static String nice(String id) {
        if (id == null || id.isEmpty()) return "";
        return Character.toUpperCase(id.charAt(0)) + id.substring(1).toLowerCase();
    }
}
