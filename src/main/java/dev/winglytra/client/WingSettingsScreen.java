package dev.winglytra.client;

import dev.winglytra.WingColors;
import dev.winglytra.WingConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Wing-Lytra settings, opened from Mod Menu (Mods -> Wing-Lytra -> settings icon). Changes save and apply immediately. */
public final class WingSettingsScreen extends Screen {
    private static final String[] POSES = {"folded", "relaxed", "proud"};
    private static final String[] DENSITIES = {"light", "normal", "full"};

    private final Screen parent;
    private Button presetButton;
    private EditBox rootBox, mainBox, tipBox;
    private int colX0, colX1, colW, top, barY;

    public WingSettingsScreen(Screen parent) {
        super(Component.literal("Wing-Lytra"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        resetArmed = false;
        WingConfig c = WingConfig.get();
        colW = 150;
        colX0 = this.width / 2 - colW - 5;
        colX1 = this.width / 2 + 5;
        top = Math.max(34, this.height / 2 - 124);
        barY = top - 10;
        int gap = 24;

        // ---------------- left column: look
        int y = top;
        toggle(colX0, y, "Wings", () -> c.enabled, v -> c.enabled = v);
        y += gap;
        addRenderableWidget(Button.builder(Component.literal("<"), b -> cyclePreset(-1)).bounds(colX0, y, 20, 20).build());
        presetButton = addRenderableWidget(Button.builder(presetLabel(), b -> cyclePreset(1)).bounds(colX0 + 22, y, colW - 44, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> cyclePreset(1)).bounds(colX0 + colW - 20, y, 20, 20).build());
        y += gap;
        toggle(colX0, y, "Shimmer", () -> c.shimmer, v -> c.shimmer = v);
        y += gap;
        rootBox = colorBox(colX0, y, c.customRoot, v -> c.customRoot = v);
        y += gap;
        mainBox = colorBox(colX0, y, c.customMain, v -> c.customMain = v);
        y += gap;
        tipBox = colorBox(colX0, y, c.customTip, v -> c.customTip = v);
        y += gap;
        toggle(colX0, y, "Hide cape with wings", () -> c.hideCapeWithWings, v -> c.hideCapeWithWings = v);

        // ---------------- right column: shape and motion
        y = top;
        slider(colX1, y, "Wing size", 0.75f, 1.5f, () -> c.wingSize, v -> c.wingSize = v);
        y += gap;
        slider(colX1, y, "Feather thickness", 0.5f, 2f, () -> c.featherThickness, v -> c.featherThickness = v);
        y += gap;
        cycle(colX1, y, "Idle pose", POSES, () -> c.idlePose, v -> c.idlePose = v);
        y += gap;
        cycle(colX1, y, "Feathers when folded", DENSITIES, () -> c.featherDensity, v -> c.featherDensity = v);
        y += gap;
        slider(colX1, y, "Idle liveliness", 0f, 2f, () -> c.idleLiveliness, v -> c.idleLiveliness = v);
        y += gap;
        slider(colX1, y, "Flap strength", 0f, 2f, () -> c.flapStrength, v -> c.flapStrength = v);
        y += gap;
        addRenderableWidget(Button.builder(Component.literal("My presets..."), b -> this.minecraft.gui.setScreen(new WingPresetsScreen(this)))
                .bounds(colX1, y, colW, 20).build());

        // ---------------- skin with wings (full width row)
        y += gap;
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
        }).bounds(colX0, y, colW, 20).build());
        String[] arms = {"same", "wide", "slim"};
        cycle(colX1, y, "Arms", arms, () -> c.wingSkinArms, v -> c.wingSkinArms = v, 72);
        addRenderableWidget(Button.builder(Component.literal("Open skins folder"), b -> SkinSwap.openFolder())
                .bounds(colX1 + 76, y, colW - 76, 20).build());

        y += gap + 6;
        // Reset asks for a second click, so a stray click can't wipe your look.
        addRenderableWidget(Button.builder(Component.literal("Reset to default"), b -> {
            if (!resetArmed) {
                resetArmed = true;
                b.setMessage(Component.literal("Click again to reset"));
            } else {
                resetDefaults();
            }
        }).bounds(colX0, y, colW, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(colX1, y, colW, 20).build());
    }

    private boolean resetArmed;

    // ---------------------------------------------------------------- widgets

    private void toggle(int x, int y, String name, Supplier<Boolean> get, Consumer<Boolean> set) {
        addRenderableWidget(Button.builder(label(name, get.get() ? "ON" : "OFF"), b -> {
            set.accept(!get.get());
            save();
            b.setMessage(label(name, get.get() ? "ON" : "OFF"));
        }).bounds(x, y, colW, 20).build());
    }

    private void cycle(int x, int y, String name, String[] values, Supplier<String> get, Consumer<String> set) {
        cycle(x, y, name, values, get, set, colW);
    }

    private void cycle(int x, int y, String name, String[] values, Supplier<String> get, Consumer<String> set, int width) {
        addRenderableWidget(Button.builder(label(name, nice(get.get())), b -> {
            int i = 0;
            for (int k = 0; k < values.length; k++) if (values[k].equalsIgnoreCase(get.get())) i = k;
            set.accept(values[(i + 1) % values.length]);
            save();
            b.setMessage(label(name, nice(get.get())));
        }).bounds(x, y, width, 20).build());
    }

    private void slider(int x, int y, String name, float min, float max, Supplier<Float> get, Consumer<Float> set) {
        double start = (get.get() - min) / (max - min);
        addRenderableWidget(new AbstractSliderButton(x, y, colW, 20, Component.empty(), Math.max(0, Math.min(1, start))) {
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

    /** "Root/Main/Tip" hex box: typing a valid colour switches the preset to Custom. */
    private EditBox colorBox(int x, int y, String value, Consumer<String> set) {
        EditBox box = new EditBox(this.font, x + 40, y, 84, 20, Component.literal("Colour"));
        box.setMaxLength(7);
        box.setValue(value == null ? "" : value);
        box.setHint(Component.literal("#RRGGBB"));
        box.setResponder(s -> {
            if (!WingColors.isColor(s)) return;
            set.accept(WingColors.hex(WingColors.parse(s, 0)));
            WingConfig.get().colorPreset = "custom";
            save();
            presetButton.setMessage(presetLabel());
        });
        return addRenderableWidget(box);
    }

    private void cyclePreset(int dir) {
        WingConfig c = WingConfig.get();
        c.colorPreset = WingColors.next(c.colorPreset, dir).id();
        save();
        presetButton.setMessage(presetLabel());
    }

    private void resetDefaults() {
        WingConfig.get().resetLook();
        save();
        refresh();
    }

    /** Rebuilds the widgets so every button shows the current settings (after a reset or loading a preset). */
    void refresh() {
        resetArmed = false;
        this.clearWidgets();
        this.init();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        WingConfig c = WingConfig.get();
        String t = "Wing-Lytra";
        g.text(this.font, t, this.width / 2 - this.font.width(t) / 2, top - 26, 0xFFE4DCFF);

        // Colour bar: quill -> body -> tip of an outer feather, exactly as the wings are tinted right now.
        int x0 = colX0, x1 = colX1 + colW, w = x1 - x0;
        long now = System.currentTimeMillis();
        WingColors.Ramp ramp = new WingColors.Ramp();
        WingColors.fill(ramp, c, 1f, false, (now % 1_000_000L) / 50f);
        WingColors.Preset p = WingColors.preset(c.colorPreset);
        for (int i = 0; i < w; i++) {
            int col = ramp.flat ? (p.texture() == WingColors.Texture.ORIGINAL ? 0xFF45434F : 0xFFC9C6D6) : ramp.at(i / (float) (w - 1));
            g.fill(x0 + i, barY, x0 + i + 1, barY + 5, col);
        }

        // Labels and swatches for the custom colour boxes.
        drawColorRow(g, rootBox, "Root", c.customRoot);
        drawColorRow(g, mainBox, "Main", c.customMain);
        drawColorRow(g, tipBox, "Tip", c.customTip);

        String err = SkinSwap.error;
        String hint = err != null ? err : "Put on an elytra to spread your wings. Only you see them.";
        g.text(this.font, hint, this.width / 2 - this.font.width(hint) / 2, this.height - 14, err != null ? 0xFFFF9C9C : 0xFF9C93C0);
    }

    private void drawColorRow(GuiGraphicsExtractor g, EditBox box, String name, String value) {
        if (box == null) return;
        int y = box.getY();
        g.text(this.font, name, colX0 + 2, y + 6, 0xFFE0E0E0);
        int sx = colX0 + colW - 22;
        g.fill(sx, y, sx + 22, y + 20, 0xFF000000);
        g.fill(sx + 1, y + 1, sx + 21, y + 19, 0xFF000000 | WingColors.parse(value, 0x808080));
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
        if (n.length() > 14) n = n.substring(0, 13) + "2026";
        return Component.literal("Skin with wings: " + n);
    }

    private static Component presetLabel() { return Component.literal(WingColors.preset(WingConfig.get().colorPreset).name()); }

    private static String nice(String id) {
        if (id == null || id.isEmpty()) return "";
        return Character.toUpperCase(id.charAt(0)) + id.substring(1).toLowerCase();
    }
}
