package dev.winglytra.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.winglytra.WingColors;
import dev.winglytra.WingConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Wing-Lytra settings (Mod Menu -> Wing-Lytra). One floating panel: a sidebar with a live preview of your wings in
 * their current colours, the master switch and the pages; on the right, the page's own controls (switches, sliders,
 * segmented pickers, colour cards), drawn by this screen and scrollable when they don't fit. Every change saves and
 * applies immediately.
 */
public final class WingSettingsScreen extends Screen {
    private enum Page {
        COLOURS("Colours", Items.PAINTING, "Pick a preset, or fine-tune your own"),
        SHAPE("Shape & motion", Items.FEATHER, "Size, feathers and how the wings move"),
        SKIN("Skin", Items.PLAYER_HEAD, "Wear a different skin while your wings are out"),
        LOOKS("Saved looks", Items.WRITABLE_BOOK, "Save your whole look and load it back");
        final String label, hint;
        final Item icon;
        Page(String label, Item icon, String hint) { this.label = label; this.icon = icon; this.hint = hint; }
    }

    /** Remembered across openings, so you land back on the page you were using. */
    private static Page page = Page.COLOURS;

    private static final int NAV_H = 22;
    private static final String[] POSES = {"folded", "relaxed", "proud"};
    private static final String[] DENSITIES = {"light", "normal", "full"};
    private static final String[] ARMS = {"same", "wide", "slim"};

    private final Screen parent;
    private int px, py, pw, ph, sw, cx, cy, cw, ch;
    private boolean compact;                     // short window: no preview card in the sidebar
    private int scroll, contentH;
    private final List<Control> controls = new ArrayList<>();
    private Control dragging;
    private EditBox nameBox;
    private Control nameAnchor;
    private String status;
    private int statusColor;
    private boolean resetArmed;
    private String armedDelete;
    private int mouseX, mouseY;

    public WingSettingsScreen(Screen parent) {
        super(Component.literal("Wing-Lytra"));
        this.parent = parent;
    }

    // ================================================================ layout

    @Override
    protected void init() {
        pw = Math.min(this.width - 16, 600);
        ph = Math.min(this.height - 16, 340);
        int nav = 0;
        for (Page p : Page.values()) nav = Math.max(nav, this.font.width(p.label));
        sw = Math.max(118, Math.min(180, nav + 46));
        px = (this.width - pw) / 2;
        py = (this.height - ph) / 2;
        compact = ph < 260;
        cx = px + sw + 12;
        cw = px + pw - 12 - cx;
        cy = py + 34;
        ch = py + ph - 10 - cy;
        build();
    }

    /** Re-creates the page's controls (after a page change, a reset, loading a look, or coming back from the wheel). */
    void refresh() {
        int keep = scroll;
        this.clearWidgets();
        this.init();
        scroll = Math.min(keep, Math.max(0, contentH - ch));
    }

    private void build() {
        controls.clear();
        nameBox = null;
        nameAnchor = null;
        WingConfig c = WingConfig.get();
        int y = 0;
        switch (page) {
            case COLOURS -> {
                y = header(y, "Presets");
                int cardW = 0;
                for (WingColors.Preset p : WingColors.PRESETS) {
                    if (p.id().equals("custom")) continue;
                    cardW = Math.max(cardW, this.font.width(presetName(p)) + 14);
                }
                int cols = Math.max(1, Math.min(4, (cw + 6) / (Math.max(84, cardW) + 6)));
                cardW = (cw - (cols - 1) * 6) / cols;
                int i = 0;
                for (WingColors.Preset p : WingColors.PRESETS) {
                    if (p.id().equals("custom")) continue;
                    controls.add(new PresetCard(p, (i % cols) * (cardW + 6), y + (i / cols) * 40, cardW, 34));
                    i++;
                }
                y += ((i + cols - 1) / cols) * 40 + 6;
                y = header(y, "Your own colours");
                int sw3 = (cw - 12) / 3;
                controls.add(new Swatch(ColorWheelScreen.Part.ROOT, 0, y, sw3));
                controls.add(new Swatch(ColorWheelScreen.Part.MAIN, sw3 + 6, y, sw3));
                controls.add(new Swatch(ColorWheelScreen.Part.TIP, 2 * (sw3 + 6), y, cw - 2 * (sw3 + 6)));
                y += 44;
                controls.add(new Toggle("Shimmer", "A soft band of light along the wings", y, () -> c.shimmer, v -> c.shimmer = v));
                y += 34;
            }
            case SHAPE -> {
                y = header(y, "Shape");
                controls.add(new Slider("Wing size", 0.75f, 1.5f, y, () -> c.wingSize, v -> c.wingSize = v)); y += 40;
                controls.add(new Slider("Feather thickness", 0.5f, 2f, y, () -> c.featherThickness, v -> c.featherThickness = v)); y += 40;
                controls.add(new Segmented("Idle pose", POSES, y, () -> c.idlePose, v -> c.idlePose = v)); y += 44;
                controls.add(new Segmented("Feathers when folded", DENSITIES, y, () -> c.featherDensity, v -> c.featherDensity = v)); y += 50;
                y = header(y, "Motion");
                controls.add(new Slider("Idle liveliness", 0f, 2f, y, () -> c.idleLiveliness, v -> c.idleLiveliness = v)); y += 40;
                controls.add(new Slider("Flap strength", 0f, 2f, y, () -> c.flapStrength, v -> c.flapStrength = v)); y += 40;
            }
            case SKIN -> {
                y = header(y, "Skin while flying");
                List<String> files = SkinSwap.list();
                controls.add(new SkinRow("", y)); y += 26;
                for (String f : files) { controls.add(new SkinRow(f, y)); y += 26; }
                if (files.isEmpty()) { controls.add(new Note("No skins yet: open the folder and drop a 64x64 skin PNG in it.", y, Ui.MUTED)); y += 16; }
                int bw = this.font.width("Open skins folder") + 24;
                controls.add(new Action(() -> "Open skins folder", 0, y, bw, false, SkinSwap::openFolder)); y += 30;
                controls.add(new Segmented("Arms", ARMS, y, () -> c.wingSkinArms, v -> c.wingSkinArms = v)); y += 50;
                y = header(y, "Cape");
                controls.add(new Toggle("Hide cape with wings", "Your cape tucks away while the wings are out", y, () -> c.hideCapeWithWings, v -> c.hideCapeWithWings = v));
                y += 34;
            }
            case LOOKS -> {
                y = header(y, "Save this look");
                int saveW = this.font.width("Save") + 26;
                nameAnchor = new Control(0, y, cw - saveW - 6, 20) { @Override void draw(GuiGraphicsExtractor g, boolean hover) {} };
                controls.add(nameAnchor);
                controls.add(new Action(() -> "Save", cw - saveW, y, saveW, true, this::saveLook));
                nameBox = new EditBox(this.font, 0, 0, nameAnchor.w, 20, Component.literal("Look name"));
                nameBox.setMaxLength(32);
                nameBox.setHint(Component.literal("Name, e.g. Frost"));
                addRenderableWidget(nameBox);
                y += 26;
                if (status != null) { controls.add(new Note(status, y, statusColor)); y += 14; }
                y += 6;
                y = header(y, "Your looks");
                if (c.savedLooks.isEmpty()) { controls.add(new Note("Nothing saved yet.", y, Ui.MUTED)); y += 18; }
                for (WingConfig.Look l : c.savedLooks) { controls.add(new LookRow(l, y)); y += 28; }
                y += 8;
                int rw = Math.max(this.font.width("Click again to reset"), this.font.width("Reset to default")) + 24;
                controls.add(new Action(() -> resetArmed ? "Click again to reset" : "Reset to default", 0, y, rw, false, () -> {
                    if (!resetArmed) { resetArmed = true; return; }
                    resetArmed = false;
                    WingConfig.get().resetLook();
                    WingConfig.get().save();
                    setStatus("Back to the default look", Ui.GOOD);
                })); y += 26;
            }
        }
        contentH = y;
    }

    private int header(int y, String text) {
        controls.add(new Note(text.toUpperCase(java.util.Locale.ROOT), y, Ui.ACCENT));
        return y + 16;
    }

    private void setStatus(String s, int color) {
        status = s;
        statusColor = color;
        refresh();
    }

    private void saveLook() {
        String name = nameBox == null ? "" : nameBox.getValue().trim();
        if (name.isEmpty()) { setStatus("Type a name first", Ui.DANGER); return; }
        WingConfig c = WingConfig.get();
        boolean replaced = c.savedLooks.stream().anyMatch(l -> l.name.equalsIgnoreCase(name));
        c.saveLook(name);
        setStatus((replaced ? "Updated \"" : "Saved \"") + name + "\"", Ui.GOOD);
    }

    private static String presetName(WingColors.Preset p) {
        if (p.id().equals("theme")) return "Theme: " + WingColors.themeName(WingColors.themeSource.get());
        if (p.id().equals("rainbow")) return "Rainbow";
        return p.name();
    }

    /** Switching from a preset to Custom: start from the colours the wings have right now, not from old custom ones. */
    static void startCustomFromCurrent() {
        WingConfig c = WingConfig.get();
        WingColors.Ramp r = new WingColors.Ramp();
        WingColors.fill(r, c, 1f, false, 0);
        if (!r.flat) { c.customRoot = WingColors.hex(r.root); c.customMain = WingColors.hex(r.main); c.customTip = WingColors.hex(r.tip); }
        c.colorPreset = "custom";
        c.save();
    }

    private static float time() { return (System.currentTimeMillis() % 1_000_000L) / 50f; }

    // ================================================================ drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
        super.extractBackground(g, mx, my, pt);
        mouseX = mx; mouseY = my;
        g.fill(0, 0, this.width, this.height, Ui.SHADE);

        // Panel and sidebar
        Ui.box(g, px - 1, py - 1, pw + 2, ph + 2, Ui.PANEL, 0xFF2A3A5C);
        Ui.round(g, px, py, sw, ph, Ui.SIDEBAR);
        g.fill(px + sw - 1, py + 6, px + sw, py + ph - 6, Ui.LINE);
        drawSidebar(g, mx, my);

        // Page title and what it's for
        g.text(this.font, page.label, cx, py + 10, Ui.TEXT, false);
        g.text(this.font, Ui.fit(this.font, page.hint, cw), cx, py + 21, Ui.MUTED, false);

        // Page content, clipped to the content area and scrolled
        int max = Math.max(0, contentH - ch);
        scroll = Math.max(0, Math.min(scroll, max));
        g.enableScissor(cx - 2, cy, cx + cw + 2, cy + ch);
        for (Control c : controls) {
            int sy = c.sy();
            if (sy + c.h < cy || sy > cy + ch) continue;
            c.draw(g, c.hoverable && in(mx, my) && c.hit(mx, my));
        }
        g.disableScissor();
        if (max > 0) {                                            // thin scrollbar
            int barH = Math.max(16, ch * ch / contentH), barY = cy + (int) ((ch - barH) * (scroll / (float) max));
            Ui.round(g, px + pw - 6, cy, 3, ch, 0xFF161F33);
            Ui.round(g, px + pw - 6, barY, 3, barH, Ui.ACCENT_DIM);
        }

        // The look-name box is a real text field: keep it on its anchor, hidden while scrolled out of view.
        if (nameBox != null && nameAnchor != null) {
            int ny = nameAnchor.sy();
            nameBox.setX(nameAnchor.sx());
            nameBox.setY(ny);
            nameBox.setVisible(ny >= cy && ny + 20 <= cy + ch);
        }
    }

    private boolean in(double mx, double my) { return Ui.in(mx, my, cx - 2, cy, cw + 4, ch); }

    private int navTop() { return compact ? py + 30 : py + 96; }

    private void drawSidebar(GuiGraphicsExtractor g, int mx, int my) {
        int x = px + 8, w = sw - 16;
        int titleY;
        if (!compact) {
            // Live preview: the wing item in your current wing colours (animates for Rainbow and Shimmer).
            Ui.box(g, x, py + 8, w, 60, 0xFF0F1628, Ui.LINE);
            updatePreview();
            if (preview != null) g.blit(RenderPipelines.GUI_TEXTURED, PREVIEW_ID, px + sw / 2 - 24, py + 14, 0, 0, 48, 48, 16, 16, 16, 16);
            titleY = py + 74;
        } else titleY = py + 10;
        g.text(this.font, "Wing-Lytra", px + sw / 2 - this.font.width("Wing-Lytra") / 2, titleY, Ui.TEXT, false);

        int y = navTop();
        for (Page p : Page.values()) {
            boolean sel = p == page, hover = Ui.in(mx, my, x, y, w, NAV_H);
            if (sel) { Ui.round(g, x, y, w, NAV_H, Ui.ACCENT_DIM); g.fill(x, y + 4, x + 2, y + NAV_H - 4, Ui.ACCENT); }
            else if (hover) Ui.round(g, x, y, w, NAV_H, Ui.CARD);
            g.item(new ItemStack(p.icon), x + 4, y + 3);
            g.text(this.font, Ui.fit(this.font, p.label, w - 28), x + 24, y + 7, sel ? Ui.TEXT : (hover ? Ui.TEXT : Ui.MUTED), false);
            y += NAV_H + 3;
        }

        // Master switch and Done at the bottom
        WingConfig c = WingConfig.get();
        int by = py + ph - 52;
        boolean hov = Ui.in(mx, my, x, by, w, 20);
        Ui.round(g, x, by, w, 20, hov ? Ui.CARD_HOVER : Ui.CARD);
        g.text(this.font, "Wings", x + 6, by + 6, Ui.TEXT, false);
        Ui.toggle(g, x + w - 26, by + 4, c.enabled);
        Ui.button(g, this.font, "Done", x, py + ph - 28, w, 20, Ui.in(mx, my, x, py + ph - 28, w, 20), true);
    }

    // ---------------------------------------------------------------- live wing preview

    private static final Identifier PREVIEW_ID = Identifier.fromNamespaceAndPath("winglytra", "settings_preview");
    private static DynamicTexture preview;
    private static int[] basePixels;
    private static float baseLo, baseHi;
    private static long previewAt;

    private static void updatePreview() {
        long now = System.currentTimeMillis();
        if (preview != null && now - previewAt < 80) return;
        previewAt = now;
        try {
            if (basePixels == null) {
                var res = Minecraft.getInstance().getResourceManager()
                        .getResource(Identifier.fromNamespaceAndPath("winglytra", "textures/item/void_wings.png"));
                if (res.isEmpty()) return;
                try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
                    basePixels = new int[256];
                    baseLo = 1; baseHi = 0;
                    for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                        int p = img.getPixel(x, y);
                        basePixels[y * 16 + x] = p;
                        if ((p >>> 24) == 0) continue;
                        float v = WingColors.toHsv(p & 0xFFFFFF)[2];
                        baseLo = Math.min(baseLo, v); baseHi = Math.max(baseHi, v);
                    }
                }
            }
            if (preview == null) {
                preview = new DynamicTexture(() -> "Wing-Lytra settings preview", new NativeImage(16, 16, true));
                Minecraft.getInstance().getTextureManager().register(PREVIEW_ID, preview);
            }
            WingColors.Ramp ramp = new WingColors.Ramp();
            WingColors.fill(ramp, WingConfig.get(), 1f, false, time());
            NativeImage out = preview.getPixels();
            for (int i = 0; i < 256; i++) {
                int p = basePixels[i], a = p >>> 24;
                if (a == 0) { out.setPixel(i % 16, i / 16, 0); continue; }
                if (ramp.flat) { out.setPixel(i % 16, i / 16, p); continue; }
                float v = (WingColors.toHsv(p & 0xFFFFFF)[2] - baseLo) / Math.max(0.01f, baseHi - baseLo);
                out.setPixel(i % 16, i / 16, (a << 24) | (ramp.at(v) & 0xFFFFFF));
            }
            preview.upload();
        } catch (Exception ignored) {
            // no preview is fine; the rest of the screen works without it
        }
    }

    // ================================================================ input

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        double mx = e.x(), my = e.y();
        if (e.button() == 0) {
            // Sidebar
            int x = px + 8, w = sw - 16, y = navTop();
            for (Page p : Page.values()) {
                if (Ui.in(mx, my, x, y, w, NAV_H)) {
                    if (page != p) { page = p; scroll = 0; status = null; resetArmed = false; armedDelete = null; refresh(); }
                    return true;
                }
                y += NAV_H + 3;
            }
            if (Ui.in(mx, my, x, py + ph - 52, w, 20)) { WingConfig c = WingConfig.get(); c.enabled = !c.enabled; c.save(); return true; }
            if (Ui.in(mx, my, x, py + ph - 28, w, 20)) { onClose(); return true; }
            // Page controls
            if (in(mx, my)) {
                for (Control c : controls) {
                    if (c.hoverable && c.hit(mx, my)) {
                        c.click(mx, my);
                        if (c instanceof Slider) dragging = c;
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (dragging != null) { dragging.click(e.x(), e.y()); return true; }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (dragging != null) { dragging = null; WingConfig.get().save(); return true; }
        return super.mouseReleased(e);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (in(mx, my)) { scroll -= (int) (sy * 18); return true; }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (nameBox != null && nameBox.isFocused() && (e.key() == 257 || e.key() == 335)) { saveLook(); return true; }   // Enter
        return super.keyPressed(e);
    }

    @Override
    public void onClose() {
        WingConfig.get().save();
        this.minecraft.gui.setScreen(parent);
    }

    // ================================================================ controls

    /** Something on a page. x / y are relative to the content area; drawn and hit-tested in screen space. */
    private abstract class Control {
        final int x, y, w, h;
        boolean hoverable = true;
        Control(int x, int y, int w, int h) { this.x = x; this.y = y; this.w = w; this.h = h; }
        int sx() { return cx + x; }
        int sy() { return cy + y - scroll; }
        boolean hit(double mx, double my) { return Ui.in(mx, my, sx(), sy(), w, h); }
        abstract void draw(GuiGraphicsExtractor g, boolean hover);
        void click(double mx, double my) {}
    }

    /** A line of text: section headers, hints, status. */
    private final class Note extends Control {
        final String text; final int color;
        Note(String text, int y, int color) { super(0, y, cw, 12); this.text = text; this.color = color; hoverable = false; }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) { g.text(font, Ui.fit(font, text, w), sx(), sy() + 2, color, false); }
    }

    private final class Toggle extends Control {
        final String label, sub; final Supplier<Boolean> get; final Consumer<Boolean> set;
        Toggle(String label, String sub, int y, Supplier<Boolean> get, Consumer<Boolean> set) {
            super(0, y, cw, 28); this.label = label; this.sub = sub; this.get = get; this.set = set;
        }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            Ui.round(g, sx(), sy(), w, h, hover ? Ui.CARD_HOVER : Ui.CARD);
            g.text(font, label, sx() + 8, sy() + 5, Ui.TEXT, false);
            g.text(font, Ui.fit(font, sub, w - 48), sx() + 8, sy() + 16, Ui.MUTED, false);
            Ui.toggle(g, sx() + w - 30, sy() + 8, get.get());
        }
        @Override void click(double mx, double my) { set.accept(!get.get()); WingConfig.get().save(); }
    }

    private final class Slider extends Control {
        final String label; final float min, max; final Supplier<Float> get; final Consumer<Float> set;
        Slider(String label, float min, float max, int y, Supplier<Float> get, Consumer<Float> set) {
            super(0, y, cw, 34); this.label = label; this.min = min; this.max = max; this.get = get; this.set = set;
        }
        int trackX() { return sx() + 8; }
        int trackW() { return w - 16; }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            Ui.round(g, sx(), sy(), w, h, hover || dragging == this ? Ui.CARD_HOVER : Ui.CARD);
            String val = Math.round(get.get() * 100) + "%";
            g.text(font, label, sx() + 8, sy() + 6, Ui.TEXT, false);
            g.text(font, val, sx() + w - 8 - font.width(val), sy() + 6, Ui.ACCENT, false);
            float f = Math.max(0, Math.min(1, (get.get() - min) / (max - min)));
            int tx = trackX(), tw = trackW(), ty = sy() + 22, fill = Math.round(tw * f);
            Ui.round(g, tx, ty, tw, 4, Ui.OFF);
            if (fill > 0) Ui.round(g, tx, ty, Math.max(4, fill), 4, Ui.ACCENT);
            Ui.round(g, tx + fill - 3, ty - 4, 7, 12, 0xFFEAF1FB);
        }
        @Override void click(double mx, double my) {
            float f = (float) Math.max(0, Math.min(1, (mx - trackX()) / trackW()));
            float v = min + f * (max - min);
            set.accept(Math.round(v * 20f) / 20f);                  // 5% steps
        }
    }

    private final class Segmented extends Control {
        final String label; final String[] values; final Supplier<String> get; final Consumer<String> set;
        Segmented(String label, String[] values, int y, Supplier<String> get, Consumer<String> set) {
            super(0, y, cw, 38); this.label = label; this.values = values; this.get = get; this.set = set;
        }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            Ui.round(g, sx(), sy(), w, h, Ui.CARD);
            g.text(font, label, sx() + 8, sy() + 5, Ui.TEXT, false);
            int segW = (w - 16 - (values.length - 1) * 3) / values.length;
            for (int i = 0; i < values.length; i++) {
                int x = sx() + 8 + i * (segW + 3), y = sy() + 17;
                boolean sel = values[i].equalsIgnoreCase(get.get());
                boolean hov = Ui.in(mouseX, mouseY, x, y, segW, 15);
                Ui.round(g, x, y, segW, 15, sel ? Ui.ACCENT : (hov ? Ui.CARD_HOVER : 0xFF0F1628));
                String t = Ui.fit(font, nice(values[i]), segW - 6);
                g.text(font, t, x + segW / 2 - font.width(t) / 2, y + 4, sel ? 0xFF0A1424 : Ui.TEXT, false);
            }
        }
        @Override void click(double mx, double my) {
            int segW = (w - 16 - (values.length - 1) * 3) / values.length;
            for (int i = 0; i < values.length; i++) {
                int x = sx() + 8 + i * (segW + 3);
                if (Ui.in(mx, my, x, sy() + 17, segW, 15)) { set.accept(values[i]); WingConfig.get().save(); }
            }
        }
    }

    /** One colour preset: its name and a strip of its colours. The one you're wearing is outlined. */
    private final class PresetCard extends Control {
        final WingColors.Preset p;
        PresetCard(WingColors.Preset p, int x, int y, int w, int h) { super(x, y, w, h); this.p = p; }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            WingConfig c = WingConfig.get();
            boolean sel = p.id().equals(c.colorPreset);
            Ui.box(g, sx(), sy(), w, h, hover ? Ui.CARD_HOVER : Ui.CARD, sel ? Ui.ACCENT : (hover ? Ui.ACCENT_DIM : Ui.CARD));
            String name = Ui.fit(font, presetName(p), w - 10);
            g.text(font, name, sx() + w / 2 - font.width(name) / 2, sy() + 6, sel ? Ui.TEXT : 0xFFC9D3E6, false);
            String real = c.colorPreset;
            c.colorPreset = p.id();
            WingColors.Ramp r = new WingColors.Ramp();
            WingColors.fill(r, c, 1f, false, time());
            c.colorPreset = real;                                   // only borrowed to read this preset's colours
            int x0 = sx() + 6, sw = w - 12, y0 = sy() + h - 11;
            for (int k = 0; k < sw; k++) {
                int col = r.flat ? (p.texture() == WingColors.Texture.ORIGINAL ? 0xFF45434F : 0xFFC9C6D6) : r.at(k / (float) (sw - 1));
                g.fill(x0 + k, y0, x0 + k + 1, y0 + 5, col);
            }
        }
        @Override void click(double mx, double my) {
            WingConfig c = WingConfig.get();
            c.colorPreset = p.id();
            c.save();
        }
    }

    /** Root / Main / Tip: shows the colour the wings have there now; opens the colour wheel to fine-tune it. */
    private final class Swatch extends Control {
        final ColorWheelScreen.Part part;
        Swatch(ColorWheelScreen.Part part, int x, int y, int w) { super(x, y, w, 38); this.part = part; }
        int color() {
            WingColors.Ramp r = new WingColors.Ramp();
            WingColors.fill(r, WingConfig.get(), 1f, false, time());
            if (r.flat) return 0xC9C6D6;
            return switch (part) { case ROOT -> r.root; case MAIN -> r.main; case TIP -> r.tip; };
        }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            boolean custom = "custom".equals(WingConfig.get().colorPreset);
            Ui.box(g, sx(), sy(), w, h, hover ? Ui.CARD_HOVER : Ui.CARD, custom ? Ui.ACCENT_DIM : (hover ? Ui.ACCENT_DIM : Ui.CARD));
            int col = color();
            Ui.box(g, sx() + 6, sy() + 6, 26, 26, 0xFF000000 | col, 0xFF000000);
            g.text(font, Ui.fit(font, part.label, w - 42), sx() + 38, sy() + 8, Ui.TEXT, false);
            g.text(font, Ui.fit(font, WingColors.hex(col), w - 42), sx() + 38, sy() + 21, Ui.MUTED, false);
        }
        @Override void click(double mx, double my) {
            if (!"custom".equals(WingConfig.get().colorPreset)) startCustomFromCurrent();
            minecraft.gui.setScreen(new ColorWheelScreen(WingSettingsScreen.this, part));
        }
    }

    private final class Action extends Control {
        final Supplier<String> label; final boolean primary; final Runnable run;
        Action(Supplier<String> label, int x, int y, int w, boolean primary, Runnable run) {
            super(x, y, w, 20); this.label = label; this.primary = primary; this.run = run;
        }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) { Ui.button(g, font, label.get(), sx(), sy(), w, h, hover, primary); }
        @Override void click(double mx, double my) { run.run(); }
    }

    private final class SkinRow extends Control {
        final String file;
        SkinRow(String file, int y) { super(0, y, cw, 22); this.file = file; }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            String cur = WingConfig.get().wingSkin == null ? "" : WingConfig.get().wingSkin;
            boolean sel = cur.equals(file);
            Ui.round(g, sx(), sy(), w, h, sel ? Ui.ACCENT_DIM : (hover ? Ui.CARD_HOVER : Ui.CARD));
            if (sel) g.fill(sx(), sy() + 4, sx() + 2, sy() + h - 4, Ui.ACCENT);
            String name = file.isEmpty() ? "Off (your normal skin)" : (file.toLowerCase(java.util.Locale.ROOT).endsWith(".png") ? file.substring(0, file.length() - 4) : file);
            g.text(font, Ui.fit(font, name, w - 30), sx() + 10, sy() + 7, sel ? Ui.TEXT : 0xFFC9D3E6, false);
        }
        @Override void click(double mx, double my) {
            WingConfig c = WingConfig.get();
            c.wingSkin = file;
            SkinSwap.error = null;
            if (!file.isEmpty()) SkinSwap.texture(file);            // load now, so problems show right away
            c.save();
        }
    }

    private final class LookRow extends Control {
        final WingConfig.Look look;
        LookRow(WingConfig.Look look, int y) { super(0, y, cw, 24); this.look = look; }
        int loadW() { return font.width("Load") + 16; }
        int delW() { return font.width(look.name.equals(armedDelete) ? "Sure?" : "Delete") + 16; }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            Ui.round(g, sx(), sy(), w, h, hover ? Ui.CARD_HOVER : Ui.CARD);
            int dx = sx() + w - 4 - delW(), lx = dx - 4 - loadW();
            g.text(font, Ui.fit(font, look.name, lx - sx() - 14), sx() + 8, sy() + 8, Ui.TEXT, false);
            Ui.button(g, font, "Load", lx, sy() + 3, loadW(), 18, Ui.in(mouseX, mouseY, lx, sy() + 3, loadW(), 18), true);
            boolean armed = look.name.equals(armedDelete);
            int dc = armed ? 0xFF5A2A30 : (Ui.in(mouseX, mouseY, dx, sy() + 3, delW(), 18) ? Ui.CARD_HOVER : 0xFF0F1628);
            Ui.box(g, dx, sy() + 3, delW(), 18, dc, armed ? Ui.DANGER : Ui.LINE);
            String t = armed ? "Sure?" : "Delete";
            g.text(font, t, dx + delW() / 2 - font.width(t) / 2, sy() + 8, armed ? Ui.DANGER : Ui.MUTED, false);
        }
        @Override void click(double mx, double my) {
            int dx = sx() + w - 4 - delW(), lx = dx - 4 - loadW();
            WingConfig c = WingConfig.get();
            if (Ui.in(mx, my, lx, sy() + 3, loadW(), 18)) {
                look.applyTo(c);
                c.save();
                armedDelete = null;
                setStatus("Loaded \"" + look.name + "\"", Ui.GOOD);
            } else if (Ui.in(mx, my, dx, sy() + 3, delW(), 18)) {
                if (!look.name.equals(armedDelete)) { armedDelete = look.name; return; }   // first click asks
                c.savedLooks.removeIf(l -> l.name.equals(look.name));
                c.save();
                armedDelete = null;
                setStatus("Deleted \"" + look.name + "\"", 0xFFFFD29C);
            }
        }
    }

    private static String nice(String id) {
        if (id == null || id.isEmpty()) return "";
        return Character.toUpperCase(id.charAt(0)) + id.substring(1).toLowerCase();
    }
}
