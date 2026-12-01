package dev.winglytra.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.winglytra.WingColors;
import dev.winglytra.WingConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Wing-Lytra settings (Mod Menu -> Wing-Lytra). A frosted glass panel: a sidebar with a live preview of your wings in
 * their current colours, the master switch and the pages; on the right the page's own controls (switches, sliders,
 * segmented pickers, colour cards, a name field), with smooth scrolling and quiet UI sounds. Every change saves and
 * applies immediately.
 */
public final class WingSettingsScreen extends PanelScreen {
    private enum Page {
        COLOURS("Colours", Ui.ICON_COLOURS, "Pick a preset, or fine-tune your own"),
        SHAPE("Shape & motion", Ui.ICON_FEATHER, "Size, feathers and how the wings move"),
        SKIN("Skin", Ui.ICON_SKIN, "Wear a different skin while your wings are out"),
        PRESETS("Presets", Ui.ICON_BOOK, "Save your whole look and load it back"),
        LOOKS("Looks", Ui.ICON_LOOKS, "Colour, style, size, sounds and animations of this screen");
        final String label, hint;
        final String[] icon;
        Page(String label, String[] icon, String hint) { this.label = label; this.icon = icon; this.hint = hint; }
    }

    /** Remembered across openings, so you land back on the page you were using. */
    private static Page page = Page.COLOURS;

    private static final int NAV_H = 22;
    private static final String[] POSES = {"folded", "relaxed", "proud"};
    private static final String[] DENSITIES = {"light", "normal", "full"};
    private static final String[] ARMS = {"same", "wide", "slim"};

    private final Screen parent;
    private int px, py, pw, ph, sw, cx, cy, cw, ch;
    private boolean compact;                        // short window: no preview card in the sidebar
    private float scroll, scrollTarget;
    private int contentH;
    private final List<Control> controls = new ArrayList<>();
    private Slider dragging;
    private String status;
    private int statusColor;
    private boolean resetArmed;
    private String armedDelete;
    private int mouseX, mouseY;
    // the look-name field
    private String nameText = "";
    private boolean nameFocused;
    // animation state
    private float frameDt = 0.016f, pageAnim = 1f, wingsKnob = -1f;
    private boolean relayoutAfterClick;

    public WingSettingsScreen(Screen parent) {
        super(Component.literal("Wing-Lytra"));
        this.parent = parent;
    }

    // ================================================================ layout

    @Override
    protected void layout() {
        pw = Math.min(vw - 16, 520);
        ph = Math.min(vh - 16, 300);
        int nav = 0;
        for (Page p : Page.values()) nav = Math.max(nav, this.font.width(p.label));
        sw = Math.max(112, Math.min(170, nav + 40));
        px = (vw - pw) / 2;
        py = (vh - ph) / 2;
        compact = ph < 250;
        cx = px + sw + 12;
        cw = px + pw - 14 - cx;
        cy = py + 34;
        ch = py + ph - 10 - cy;
        build();
    }

    /** Rebuilds the page's controls (after a reset, loading a look, or coming back from the colour wheel). */
    void refresh() {
        float keep = scrollTarget;
        relayout();
        scrollTarget = scroll = Math.min(keep, Math.max(0, contentH - ch));
    }

    private void build() {
        controls.clear();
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
                int cols = Math.max(1, Math.min(4, (cw + 5) / (Math.max(76, cardW) + 5)));
                cardW = (cw - (cols - 1) * 5) / cols;
                int i = 0;
                for (WingColors.Preset p : WingColors.PRESETS) {
                    if (p.id().equals("custom")) continue;
                    controls.add(new PresetCard(p, (i % cols) * (cardW + 5), y + (i / cols) * 33, cardW, 28));
                    i++;
                }
                y += ((i + cols - 1) / cols) * 33 + 6;
                y = header(y, "Your own colours");
                int w3 = (cw - 10) / 3;
                controls.add(new Swatch(ColorWheelScreen.Part.ROOT, 0, y, w3));
                controls.add(new Swatch(ColorWheelScreen.Part.MAIN, w3 + 5, y, w3));
                controls.add(new Swatch(ColorWheelScreen.Part.TIP, 2 * (w3 + 5), y, cw - 2 * (w3 + 5)));
                y += 40;
                controls.add(new Toggle("Shimmer", "A soft band of light along the wings", y, () -> c.shimmer, v -> c.shimmer = v));
                y += 32;
            }
            case SHAPE -> {
                y = header(y, "Shape");
                controls.add(new Slider("Wing size", 0.75f, 1.5f, y, () -> c.wingSize, v -> c.wingSize = v)); y += 36;
                controls.add(new Slider("Feather thickness", 0.5f, 2f, y, () -> c.featherThickness, v -> c.featherThickness = v)); y += 36;
                controls.add(new Segmented("Idle pose", POSES, y, () -> c.idlePose, v -> c.idlePose = v)); y += 40;
                controls.add(new Segmented("Feathers when folded", DENSITIES, y, () -> c.featherDensity, v -> c.featherDensity = v)); y += 46;
                y = header(y, "Motion");
                controls.add(new Slider("Idle liveliness", 0f, 2f, y, () -> c.idleLiveliness, v -> c.idleLiveliness = v)); y += 36;
                controls.add(new Slider("Flap strength", 0f, 2f, y, () -> c.flapStrength, v -> c.flapStrength = v)); y += 36;
            }
            case SKIN -> {
                y = header(y, "Skin while flying");
                List<String> files = SkinSwap.list();
                controls.add(new SkinRow("", y)); y += 24;
                for (String f : files) { controls.add(new SkinRow(f, y)); y += 24; }
                if (files.isEmpty()) { controls.add(new Note("No skins yet: open the folder and drop a 64x64 skin PNG in it.", y, Ui.MUTED)); y += 16; }
                int bw = this.font.width("Open skins folder") + 24;
                controls.add(new Action(() -> "Open skins folder", 0, y, bw, false, SkinSwap::openFolder)); y += 28;
                controls.add(new Segmented("Arms", ARMS, y, () -> c.wingSkinArms, v -> c.wingSkinArms = v)); y += 46;
                y = header(y, "Cape");
                controls.add(new Toggle("Hide cape with wings", "Your cape tucks away while the wings are out", y, () -> c.hideCapeWithWings, v -> c.hideCapeWithWings = v));
                y += 32;
            }
            case LOOKS -> {
                y = header(y, "UI colour");
                List<String[]> opts = new ArrayList<>();
                for (String[] a : Ui.ACCENTS) opts.add(new String[]{a[0], a[1]});
                opts.add(new String[]{"wings", "Match wings"});
                opts.add(new String[]{"theme", "Match theme"});
                int aw = 0;
                for (String[] o : opts) aw = Math.max(aw, this.font.width(o[1]) + 30);
                int cols = Math.max(1, Math.min(3, (cw + 5) / (aw + 5)));
                aw = (cw - (cols - 1) * 5) / cols;
                for (int i = 0; i < opts.size(); i++)
                    controls.add(new AccentCard(opts.get(i)[0], opts.get(i)[1], (i % cols) * (aw + 5), y + (i / cols) * 25, aw));
                y += ((opts.size() + cols - 1) / cols) * 25 + 6;
                y = header(y, "Style");
                controls.add(new Segmented("Panels", Ui.STYLES, y, () -> c.uiStyle, v -> c.uiStyle = v)); y += 40;
                controls.add(new Segmented("Behind the panel", Ui.BACKDROPS, y, () -> c.uiBackdrop, v -> c.uiBackdrop = v)); y += 40;
                controls.add(new Segmented("Size", Ui.SIZES, y, () -> c.uiSize, v -> { c.uiSize = v; relayoutAfterClick = true; })); y += 46;
                y = header(y, "Sound");
                controls.add(new Toggle("Sounds", "Clicks, switches, slider ticks and chimes", y, () -> c.uiSounds, v -> c.uiSounds = v)); y += 32;
                {
                    int sw = 0;
                    for (String[] s : Ui.SOUND_SETS) sw = Math.max(sw, this.font.width(s[1]) + 26);
                    int scols = Math.max(1, Math.min(3, (cw + 5) / (sw + 5)));
                    sw = (cw - (scols - 1) * 5) / scols;
                    for (int i = 0; i < Ui.SOUND_SETS.length; i++)
                        controls.add(new SoundCard(Ui.SOUND_SETS[i][0], Ui.SOUND_SETS[i][1], (i % scols) * (sw + 5), y + (i / scols) * 25, sw));
                    y += ((Ui.SOUND_SETS.length + scols - 1) / scols) * 25 + 4;
                }
                controls.add(new Slider("Volume", 0f, 1f, y, () -> c.uiVolume, v -> c.uiVolume = v)); y += 40;
                y = header(y, "Animations");
                controls.add(new Toggle("Animations", "Smooth scrolling, sliding pages and switches", y, () -> c.uiAnimations, v -> c.uiAnimations = v)); y += 32;
            }
            case PRESETS -> {
                y = header(y, "Save this look");
                int saveW = this.font.width("Save") + 26;
                controls.add(new NameField(y, cw - saveW - 5));
                controls.add(new Action(() -> "Save", cw - saveW, y, saveW, true, this::saveLook));
                y += 24;
                if (status != null) { controls.add(new Note(status, y, statusColor)); y += 14; }
                y += 6;
                y = header(y, "Your looks");
                if (c.savedLooks.isEmpty()) { controls.add(new Note("Nothing saved yet.", y, Ui.MUTED)); y += 18; }
                for (WingConfig.Look l : c.savedLooks) { controls.add(new LookRow(l, y)); y += 26; }
                y += 8;
                int rw = Math.max(this.font.width("Click again to reset"), this.font.width("Reset to default")) + 24;
                controls.add(new Action(() -> resetArmed ? "Click again to reset" : "Reset to default", 0, y, rw, false, () -> {
                    if (!resetArmed) { resetArmed = true; return; }
                    resetArmed = false;
                    WingConfig.get().resetLook();
                    WingConfig.get().save();
                    Ui.chime();
                    setStatus("Back to the default look", Ui.GOOD);
                })); y += 24;
            }
        }
        contentH = y;
    }

    private int header(int y, String text) {
        controls.add(new Note(text.toUpperCase(java.util.Locale.ROOT), y, Ui.ACCENT));
        return y + 15;
    }

    private void setStatus(String s, int color) {
        status = s;
        statusColor = color;
        refresh();
    }

    private void saveLook() {
        String name = nameText.trim();
        if (name.isEmpty()) { setStatus("Type a name first", Ui.DANGER); return; }
        WingConfig c = WingConfig.get();
        boolean replaced = c.savedLooks.stream().anyMatch(l -> l.name.equalsIgnoreCase(name));
        c.saveLook(name);
        nameText = "";
        nameFocused = false;
        Ui.chime();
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

    // ---------------------------------------------------------------- Looks (the UI's own colour, style, sounds ...)

    /** The UI colour for an option on the Looks page; "wings" and "theme" follow the wings / Frost Themes. */
    static int uiColour(String id) {
        int c;
        if (id.equals("wings")) {
            WingColors.Ramp r = new WingColors.Ramp();
            WingColors.fill(r, WingConfig.get(), 1f, false, time());
            c = r.flat ? 0xC9C6D6 : r.main;
        } else if (id.equals("theme")) {
            int[] tc = WingColors.THEME_COLORS.get(WingColors.themeSource.get());
            c = tc == null ? 0x8EC6F0 : tc[1];
        } else return Ui.accentOf(id);
        // keep it bright enough to read as an accent
        float[] hsb = java.awt.Color.RGBtoHSB((c >> 16) & 255, (c >> 8) & 255, c & 255, null);
        return java.awt.Color.HSBtoRGB(hsb[0], Math.min(hsb[1], 0.7f), Math.max(hsb[2], 0.78f)) & 0xFFFFFF;
    }

    static void applyWingLook() {
        WingConfig c = WingConfig.get();
        Ui.apply(uiColour(c.uiAccent), c.uiStyle, c.uiSounds, c.uiVolume, c.uiAnimations, c.uiSoundSet);
    }

    @Override protected void applyLook() { applyWingLook(); }
    @Override protected boolean smallUi() { return !"normal".equals(WingConfig.get().uiSize); }
    @Override protected String backdrop() { return WingConfig.get().uiBackdrop; }

    private int maxScroll() { return Math.max(0, contentH - ch); }

    // ================================================================ drawing

    @Override
    protected void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
        mouseX = mx; mouseY = my;
        frameDt = dt;
        // smooth scrolling: glide toward the target (instant with animations off)
        scrollTarget = Math.max(0, Math.min(scrollTarget, maxScroll()));
        scroll = Ui.approach(scroll, scrollTarget, dt, 14f);
        if (Math.abs(scrollTarget - scroll) < 0.3f) scroll = scrollTarget;
        pageAnim = Ui.approach(pageAnim, 1f, dt, 9f);

        Ui.panel(g, px, py, pw, ph);
        Ui.round(g, px, py, sw, ph, Ui.SIDEBAR);
        g.fill(px + sw, py + 8, px + sw + 1, py + ph - 8, Ui.LINE);
        drawSidebar(g, mx, my);

        // Page title and what it's for
        g.text(this.font, page.label, cx, py + 10, Ui.TEXT, false);
        g.text(this.font, Ui.fit(this.font, page.hint, cw), cx, py + 21, Ui.MUTED, false);

        // Page content, clipped and scrolled
        g.enableScissor(cx - 2, cy, cx + cw + 2, cy + ch);
        for (Control c : controls) {
            int sy = c.sy();
            if (sy + c.h < cy || sy > cy + ch) continue;
            c.draw(g, c.hoverable && inContent(mx, my) && c.hit(mx, my));
        }
        g.disableScissor();
        // soft fade at the edges while there's more to scroll
        if (scroll > 0.5f) g.fillGradient(cx - 2, cy, cx + cw + 2, cy + 8, 0x70000000 | Ui.FADE, Ui.FADE);
        if (scroll < maxScroll() - 0.5f) g.fillGradient(cx - 2, cy + ch - 8, cx + cw + 2, cy + ch, Ui.FADE, 0x70000000 | Ui.FADE);
        if (maxScroll() > 0) {
            int barH = Math.max(16, ch * ch / contentH), barY = cy + (int) ((ch - barH) * (scroll / maxScroll()));
            Ui.round(g, px + pw - 7, cy, 3, ch, 0x30FFFFFF);
            Ui.round(g, px + pw - 7, barY, 3, barH, Ui.ACCENT_DIM);
        }
    }

    private boolean inContent(double mx, double my) { return Ui.in(mx, my, cx - 2, cy, cw + 4, ch); }

    private int navTop() { return compact ? py + 26 : py + 90; }

    private void drawSidebar(GuiGraphicsExtractor g, int mx, int my) {
        int x = px + 8, w = sw - 16;
        int titleY;
        if (!compact) {
            // Live preview: the wing item in your current wing colours (animates for Rainbow and Shimmer).
            Ui.glass(g, x, py + 8, w, 56, Ui.FIELD, Ui.LINE);
            updatePreview();
            if (preview != null) g.blit(RenderPipelines.GUI_TEXTURED, PREVIEW_ID, px + sw / 2 - 24, py + 12, 0, 0, 48, 48, 16, 16, 16, 16);
            titleY = py + 70;
        } else titleY = py + 10;
        g.text(this.font, "Wing-Lytra", px + sw / 2 - this.font.width("Wing-Lytra") / 2, titleY, Ui.TEXT, false);

        int y = navTop();
        for (Page p : Page.values()) {
            boolean sel = p == page, hover = Ui.in(mx, my, x, y, w, NAV_H);
            if (sel) { Ui.round(g, x, y, w, NAV_H, Ui.ACCENT_DIM); g.fill(x, y + 5, x + 2, y + NAV_H - 5, Ui.ACCENT); }
            else if (hover) Ui.round(g, x, y, w, NAV_H, Ui.CARD);
            Ui.icon(g, p.icon, x + 6, y + 5, sel || hover ? Ui.TEXT : Ui.MUTED, Ui.ACCENT);
            g.text(this.font, Ui.fit(this.font, p.label, w - 30), x + 24, y + 7, sel || hover ? Ui.TEXT : Ui.MUTED, false);
            y += NAV_H + 2;
        }

        // Master switch and Done at the bottom
        WingConfig c = WingConfig.get();
        int by = py + ph - 50;
        boolean hov = Ui.in(mx, my, x, by, w, 20);
        Ui.glass(g, x, by, w, 20, hov ? Ui.CARD_HOVER : Ui.CARD, Ui.LINE);
        g.text(this.font, "Wings", x + 7, by + 6, Ui.TEXT, false);
        if (wingsKnob < 0) wingsKnob = c.enabled ? 1 : 0;
        wingsKnob = Ui.approach(wingsKnob, c.enabled ? 1 : 0, frameDt, 18f);
        Ui.toggle(g, x + w - 27, by + 4, wingsKnob);
        Ui.button(g, this.font, "Done", x, py + ph - 26, w, 18, Ui.in(mx, my, x, py + ph - 26, w, 18), true);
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
    protected void press(double mx, double my) {
        nameFocused = false;
        int x = px + 8, w = sw - 16, y = navTop();
        for (Page p : Page.values()) {
            if (Ui.in(mx, my, x, y, w, NAV_H)) {
                if (page != p) {
                    page = p; scroll = scrollTarget = 0; status = null; resetArmed = false; armedDelete = null;
                    pageAnim = 0f;                                   // the new page slides in
                    Ui.page();
                    relayout();
                }
                return;
            }
            y += NAV_H + 2;
        }
        if (Ui.in(mx, my, x, py + ph - 50, w, 20)) {
            WingConfig c = WingConfig.get();
            c.enabled = !c.enabled;
            c.save();
            Ui.toggleSound(c.enabled);
            return;
        }
        if (Ui.in(mx, my, x, py + ph - 26, w, 18)) { Ui.click(); onClose(); return; }
        if (inContent(mx, my)) {
            for (Control c : controls) {
                if (c.hoverable && c.hit(mx, my)) {
                    c.click(mx, my);
                    if (c instanceof Slider sl) dragging = sl;
                    if (relayoutAfterClick) { relayoutAfterClick = false; refresh(); }   // e.g. the Size changed
                    return;
                }
            }
        }
    }

    @Override
    protected void drag(double mx, double my) {
        if (dragging != null) dragging.click(mx, my);
    }

    @Override
    protected void release() {
        if (dragging != null) { dragging = null; WingConfig.get().save(); }
    }

    @Override
    protected boolean scrolled(double mx, double my, double amount) {
        if (!inContent(mx, my)) return false;
        scrollTarget = (float) Math.max(0, Math.min(maxScroll(), scrollTarget - amount * 24));
        return true;
    }

    @Override
    protected boolean key(KeyEvent e) {
        if (!nameFocused) return false;
        int k = e.key();
        if (k == 257 || k == 335) { saveLook(); return true; }                        // Enter
        if (k == 259) { if (!nameText.isEmpty()) nameText = nameText.substring(0, nameText.length() - 1); return true; }   // Backspace
        return false;
    }

    @Override
    protected boolean typed(CharacterEvent e) {
        if (!nameFocused || !e.isAllowedChatCharacter()) return false;
        if (nameText.length() < 32) nameText += e.codepointAsString();
        return true;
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
        int sx() { return cx + x + Math.round((1 - Ui.ease(pageAnim)) * 18); }    // slides in from the right on a page change
        int sy() { return cy + y - Math.round(scroll); }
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
            super(0, y, cw, 27); this.label = label; this.sub = sub; this.get = get; this.set = set;
        }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            Ui.glass(g, sx(), sy(), w, h, hover ? Ui.CARD_HOVER : Ui.CARD, Ui.LINE);
            g.text(font, label, sx() + 8, sy() + 5, Ui.TEXT, false);
            g.text(font, Ui.fit(font, sub, w - 48), sx() + 8, sy() + 15, Ui.MUTED, false);
            if (knob < 0) knob = get.get() ? 1 : 0;
            knob = Ui.approach(knob, get.get() ? 1 : 0, frameDt, 18f);
            Ui.toggle(g, sx() + w - 30, sy() + 8, knob);
        }
        float knob = -1;
        @Override void click(double mx, double my) {
            set.accept(!get.get());
            WingConfig.get().save();
            Ui.toggleSound(get.get());
        }
    }

    private final class Slider extends Control {
        final String label; final float min, max; final Supplier<Float> get; final Consumer<Float> set;
        Slider(String label, float min, float max, int y, Supplier<Float> get, Consumer<Float> set) {
            super(0, y, cw, 31); this.label = label; this.min = min; this.max = max; this.get = get; this.set = set;
        }
        int trackX() { return sx() + 8; }
        int trackW() { return w - 16; }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            Ui.glass(g, sx(), sy(), w, h, hover || dragging == this ? Ui.CARD_HOVER : Ui.CARD, Ui.LINE);
            String val = Math.round(get.get() * 100) + "%";
            g.text(font, label, sx() + 8, sy() + 5, Ui.TEXT, false);
            g.text(font, val, sx() + w - 8 - font.width(val), sy() + 5, Ui.ACCENT, false);
            float f = Math.max(0, Math.min(1, (get.get() - min) / (max - min)));
            int tx = trackX(), tw = trackW(), ty = sy() + 20, fill = Math.round(tw * f);
            Ui.round(g, tx, ty, tw, 4, Ui.OFF);
            if (fill > 0) Ui.round(g, tx, ty, Math.max(4, fill), 4, Ui.ACCENT);
            Ui.round(g, tx + fill - 3, ty - 3, 7, 10, 0xFFF0F6FF);
        }
        @Override void click(double mx, double my) {
            float f = (float) Math.max(0, Math.min(1, (mx - trackX()) / trackW()));
            float v = Math.round((min + f * (max - min)) * 20f) / 20f;        // 5% steps
            if (v != get.get()) { set.accept(v); Ui.tick(); }
        }
    }

    private final class Segmented extends Control {
        final String label; final String[] values; final Supplier<String> get; final Consumer<String> set;
        Segmented(String label, String[] values, int y, Supplier<String> get, Consumer<String> set) {
            super(0, y, cw, 35); this.label = label; this.values = values; this.get = get; this.set = set;
        }
        int segW() { return (w - 16 - (values.length - 1) * 3) / values.length; }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            Ui.glass(g, sx(), sy(), w, h, Ui.CARD, Ui.LINE);
            g.text(font, label, sx() + 8, sy() + 5, Ui.TEXT, false);
            int segW = segW();
            for (int i = 0; i < values.length; i++) {
                int x = sx() + 8 + i * (segW + 3), y = sy() + 16;
                boolean sel = values[i].equalsIgnoreCase(get.get());
                boolean hov = Ui.in(mouseX, mouseY, x, y, segW, 14);
                Ui.round(g, x, y, segW, 14, sel ? Ui.ACCENT : (hov ? Ui.CARD_HOVER : Ui.FIELD));
                String t = Ui.fit(font, nice(values[i]), segW - 6);
                g.text(font, t, x + segW / 2 - font.width(t) / 2, y + 3, sel ? Ui.ON_ACCENT : Ui.TEXT, false);
            }
        }
        @Override void click(double mx, double my) {
            int segW = segW();
            for (int i = 0; i < values.length; i++) {
                int x = sx() + 8 + i * (segW + 3);
                if (Ui.in(mx, my, x, sy() + 16, segW, 14) && !values[i].equalsIgnoreCase(get.get())) {
                    set.accept(values[i]);
                    WingConfig.get().save();
                    Ui.click();
                }
            }
        }
    }

    /** One colour preset: its name and a strip of its colours. The one you're wearing glows. */
    private final class PresetCard extends Control {
        final WingColors.Preset p;
        PresetCard(WingColors.Preset p, int x, int y, int w, int h) { super(x, y, w, h); this.p = p; }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            WingConfig c = WingConfig.get();
            boolean sel = p.id().equals(c.colorPreset);
            Ui.glass(g, sx(), sy(), w, h, sel ? Ui.SELECTED : (hover ? Ui.CARD_HOVER : Ui.CARD), sel ? Ui.ACCENT : (hover ? Ui.ACCENT_DIM : Ui.LINE));
            String name = Ui.fit(font, presetName(p), w - 10);
            g.text(font, name, sx() + w / 2 - font.width(name) / 2, sy() + 5, sel ? Ui.TEXT : 0xFFE0E4EA, false);
            String real = c.colorPreset;
            c.colorPreset = p.id();
            WingColors.Ramp r = new WingColors.Ramp();
            WingColors.fill(r, c, 1f, false, time());
            c.colorPreset = real;                                   // only borrowed to read this preset's colours
            int x0 = sx() + 6, sw = w - 12, y0 = sy() + h - 9;
            for (int k = 0; k < sw; k++) {
                int col = r.flat ? (p.texture() == WingColors.Texture.ORIGINAL ? 0xFF45434F : 0xFFC9C6D6) : r.at(k / (float) (sw - 1));
                g.fill(x0 + k, y0, x0 + k + 1, y0 + 4, col);
            }
        }
        @Override void click(double mx, double my) {
            WingConfig c = WingConfig.get();
            if (!p.id().equals(c.colorPreset)) { c.colorPreset = p.id(); c.save(); Ui.click(); }
        }
    }

    /** Root / Main / Tip: shows the colour the wings have there now; opens the colour wheel to fine-tune it. */
    private final class Swatch extends Control {
        final ColorWheelScreen.Part part;
        Swatch(ColorWheelScreen.Part part, int x, int y, int w) { super(x, y, w, 34); this.part = part; }
        int color() {
            WingColors.Ramp r = new WingColors.Ramp();
            WingColors.fill(r, WingConfig.get(), 1f, false, time());
            if (r.flat) return 0xC9C6D6;
            return switch (part) { case ROOT -> r.root; case MAIN -> r.main; case TIP -> r.tip; };
        }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            boolean custom = "custom".equals(WingConfig.get().colorPreset);
            Ui.glass(g, sx(), sy(), w, h, hover ? Ui.CARD_HOVER : Ui.CARD, custom || hover ? Ui.ACCENT_DIM : Ui.LINE);
            int col = color();
            Ui.round(g, sx() + 5, sy() + 5, 24, 24, 0xFF000000);
            Ui.round(g, sx() + 6, sy() + 6, 22, 22, 0xFF000000 | col);
            g.text(font, Ui.fit(font, part.label, w - 38), sx() + 34, sy() + 7, Ui.TEXT, false);
            g.text(font, Ui.fit(font, WingColors.hex(col), w - 38), sx() + 34, sy() + 19, Ui.MUTED, false);
        }
        @Override void click(double mx, double my) {
            Ui.click();
            if (!"custom".equals(WingConfig.get().colorPreset)) startCustomFromCurrent();
            minecraft.gui.setScreen(new ColorWheelScreen(WingSettingsScreen.this, part));
        }
    }

    private final class Action extends Control {
        final Supplier<String> label; final boolean primary; final Runnable run;
        Action(Supplier<String> label, int x, int y, int w, boolean primary, Runnable run) {
            super(x, y, w, 19); this.label = label; this.primary = primary; this.run = run;
        }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) { Ui.button(g, font, label.get(), sx(), sy(), w, h, hover, primary); }
        @Override void click(double mx, double my) { Ui.click(); run.run(); }
    }

    /** A UI colour choice on the Looks page: a dot of the colour and its name. */
    private final class AccentCard extends Control {
        final String id, name;
        AccentCard(String id, String name, int x, int y, int w) { super(x, y, w, 20); this.id = id; this.name = name; }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            boolean sel = id.equals(WingConfig.get().uiAccent);
            Ui.glass(g, sx(), sy(), w, h, sel ? Ui.SELECTED : (hover ? Ui.CARD_HOVER : Ui.CARD), sel ? Ui.ACCENT : (hover ? Ui.ACCENT_DIM : Ui.LINE));
            int col = uiColour(id);
            Ui.round(g, sx() + 5, sy() + 5, 10, 10, 0xFF000000);
            Ui.round(g, sx() + 6, sy() + 6, 8, 8, 0xFF000000 | col);
            g.text(font, Ui.fit(font, name, w - 26), sx() + 20, sy() + 6, sel ? Ui.TEXT : 0xFFE0E4EA, false);
        }
        @Override void click(double mx, double my) {
            WingConfig c = WingConfig.get();
            if (id.equals(c.uiAccent)) return;
            c.uiAccent = id;
            c.save();
            applyWingLook();
            Ui.click();
        }
    }

    /** The look-name text field: click it, type, press Enter or Save. */
    private final class NameField extends Control {
        NameField(int y, int w) { super(0, y, w, 19); }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            Ui.round(g, sx(), sy(), w, h, nameFocused ? Ui.ACCENT : (hover ? Ui.ACCENT_DIM : Ui.LINE));
            Ui.round(g, sx() + 1, sy() + 1, w - 2, h - 2, Ui.FIELD);
            boolean empty = nameText.isEmpty();
            String shown = empty ? "Name, e.g. Frost" : nameText;
            // keep the end of long names visible
            while (!empty && shown.length() > 1 && font.width(shown) > w - 14) shown = shown.substring(1);
            g.text(font, shown, sx() + 6, sy() + 6, empty ? Ui.MUTED : Ui.TEXT, false);
            if (nameFocused && (System.currentTimeMillis() / 500) % 2 == 0) {
                int cxp = sx() + 6 + (empty ? 0 : font.width(shown)) + 1;
                g.fill(cxp, sy() + 4, cxp + 1, sy() + h - 4, Ui.ACCENT);
            }
        }
        @Override void click(double mx, double my) { nameFocused = true; }
    }

    private final class SkinRow extends Control {
        final String file;
        SkinRow(String file, int y) { super(0, y, cw, 20); this.file = file; }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            String cur = WingConfig.get().wingSkin == null ? "" : WingConfig.get().wingSkin;
            boolean sel = cur.equals(file);
            Ui.glass(g, sx(), sy(), w, h, sel ? Ui.SELECTED : (hover ? Ui.CARD_HOVER : Ui.CARD), sel ? Ui.ACCENT : Ui.LINE);
            String name = file.isEmpty() ? "Off (your normal skin)" : (file.toLowerCase(java.util.Locale.ROOT).endsWith(".png") ? file.substring(0, file.length() - 4) : file);
            g.text(font, Ui.fit(font, name, w - 20), sx() + 9, sy() + 6, sel ? Ui.TEXT : 0xFFE0E4EA, false);
        }
        @Override void click(double mx, double my) {
            WingConfig c = WingConfig.get();
            if (file.equals(c.wingSkin)) return;
            c.wingSkin = file;
            SkinSwap.error = null;
            if (!file.isEmpty()) SkinSwap.texture(file);            // load now, so problems show right away
            c.save();
            Ui.click();
        }
    }

    private final class LookRow extends Control {
        final WingConfig.Look look;
        LookRow(WingConfig.Look look, int y) { super(0, y, cw, 22); this.look = look; }
        int loadW() { return font.width("Load") + 16; }
        int delW() { return font.width(look.name.equals(armedDelete) ? "Sure?" : "Delete") + 16; }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            Ui.glass(g, sx(), sy(), w, h, hover ? Ui.CARD_HOVER : Ui.CARD, Ui.LINE);
            int dx = sx() + w - 3 - delW(), lx = dx - 4 - loadW();
            g.text(font, Ui.fit(font, look.name, lx - sx() - 14), sx() + 8, sy() + 7, Ui.TEXT, false);
            Ui.button(g, font, "Load", lx, sy() + 3, loadW(), 16, Ui.in(mouseX, mouseY, lx, sy() + 3, loadW(), 16), true);
            boolean armed = look.name.equals(armedDelete);
            boolean dh = Ui.in(mouseX, mouseY, dx, sy() + 3, delW(), 16);
            Ui.round(g, dx, sy() + 3, delW(), 16, armed ? Ui.DANGER : (dh ? Ui.ACCENT_DIM : Ui.LINE));
            Ui.round(g, dx + 1, sy() + 4, delW() - 2, 14, armed ? 0xC05A2A30 : Ui.FIELD);
            String t = armed ? "Sure?" : "Delete";
            g.text(font, t, dx + delW() / 2 - font.width(t) / 2, sy() + 7, armed ? Ui.DANGER : Ui.MUTED, false);
        }
        @Override void click(double mx, double my) {
            int dx = sx() + w - 3 - delW(), lx = dx - 4 - loadW();
            WingConfig c = WingConfig.get();
            if (Ui.in(mx, my, lx, sy() + 3, loadW(), 16)) {
                look.applyTo(c);
                c.save();
                armedDelete = null;
                Ui.chime();
                setStatus("Loaded \"" + look.name + "\"", Ui.GOOD);
            } else if (Ui.in(mx, my, dx, sy() + 3, delW(), 16)) {
                Ui.click();
                if (!look.name.equals(armedDelete)) { armedDelete = look.name; return; }   // first click asks
                c.savedLooks.removeIf(l -> l.name.equals(look.name));
                c.save();
                armedDelete = null;
                setStatus("Deleted \"" + look.name + "\"", 0xFFFFD29C);
            }
        }
    }

    /** A sound set on the Looks page; picking one plays its chime so you hear it. */
    private final class SoundCard extends Control {
        final String id, name;
        SoundCard(String id, String name, int x, int y, int w) { super(x, y, w, 20); this.id = id; this.name = name; }
        @Override void draw(GuiGraphicsExtractor g, boolean hover) {
            boolean sel = id.equals(WingConfig.get().uiSoundSet);
            Ui.glass(g, sx(), sy(), w, h, sel ? Ui.SELECTED : (hover ? Ui.CARD_HOVER : Ui.CARD), sel ? Ui.ACCENT : (hover ? Ui.ACCENT_DIM : Ui.LINE));
            int nx = sx() + 6, ny = sy() + 5, nc = sel ? Ui.ACCENT : Ui.MUTED;   // a little note glyph
            g.fill(nx + 5, ny, nx + 6, ny + 8, nc);
            g.fill(nx + 6, ny, nx + 9, ny + 2, nc);
            g.fill(nx + 2, ny + 6, nx + 6, ny + 10, nc);
            g.text(font, Ui.fit(font, name, w - 24), sx() + 18, sy() + 6, sel ? Ui.TEXT : 0xFFE0E4EA, false);
        }
        @Override void click(double mx, double my) {
            WingConfig c = WingConfig.get();
            c.uiSoundSet = id;
            c.save();
            applyWingLook();
            Ui.chime();                                     // preview
        }
    }

    private static String nice(String id) {
        if (id == null || id.isEmpty()) return "";
        return Character.toUpperCase(id.charAt(0)) + id.substring(1).toLowerCase();
    }
}
