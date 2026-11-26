package dev.winglytra.client;

import dev.winglytra.WingColors;
import dev.winglytra.WingConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * "My presets": save the current look (colours, shape and motion) under a name, load it back, or delete it.
 * Saved looks live in config/wing-lytra.json under "savedLooks".
 */
public final class WingPresetsScreen extends Screen {
    private static final int PER_PAGE = 6;

    private final Screen parent;
    private EditBox nameBox;
    private int page;
    private String status = "";
    private int statusColor = 0xFFB9F2C4;
    private String armedDelete;             // name waiting for its second "Delete" click
    private String keptName = "";

    public WingPresetsScreen(Screen parent) {
        super(Component.literal("Wing-Lytra presets"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        WingConfig c = WingConfig.get();
        List<WingConfig.Look> looks = c.savedLooks;
        int pages = Math.max(1, (looks.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, pages - 1));

        int w = 300, x = this.width / 2 - w / 2, y = Math.max(40, this.height / 2 - 100);

        // Save row: name + button
        nameBox = new EditBox(this.font, x, y, w - 84, 20, Component.literal("Preset name"));
        nameBox.setMaxLength(32);
        nameBox.setHint(Component.literal("Name this look..."));
        nameBox.setValue(keptName);
        nameBox.setResponder(s -> keptName = s);
        addRenderableWidget(nameBox);
        addRenderableWidget(Button.builder(Component.literal("Save"), b -> save()).bounds(x + w - 80, y, 80, 20).build());
        y += 32;

        // Saved looks, one row each: load button with the name, delete button.
        int from = page * PER_PAGE;
        for (int i = from; i < Math.min(looks.size(), from + PER_PAGE); i++) {
            WingConfig.Look look = looks.get(i);
            String n = look.name;
            addRenderableWidget(Button.builder(Component.literal(n + "  (" + WingColors.preset(look.colorPreset).name() + ")"), b -> load(look))
                    .bounds(x, y, w - 84, 20).build());
            boolean armed = n.equals(armedDelete);
            addRenderableWidget(Button.builder(Component.literal(armed ? "Sure?" : "Delete"), b -> delete(n)).bounds(x + w - 80, y, 80, 20).build());
            y += 24;
        }
        if (looks.isEmpty()) y += 24;

        // Pages
        if (pages > 1) {
            int py = Math.max(y + 4, this.height / 2 + 60);
            Button prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> { page--; armedDelete = null; rebuild(); }).bounds(x, py, 20, 20).build());
            Button next = addRenderableWidget(Button.builder(Component.literal(">"), b -> { page++; armedDelete = null; rebuild(); }).bounds(x + w - 20, py, 20, 20).build());
            prev.active = page > 0;
            next.active = page < pages - 1;
        }

        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(this.width / 2 - 100, this.height - 30, 200, 20).build());
    }

    private void save() {
        String name = nameBox.getValue().trim();
        if (name.isEmpty()) {
            setStatus("Type a name first", 0xFFFF9C9C);
            return;
        }
        WingConfig c = WingConfig.get();
        boolean replaced = c.savedLooks.stream().anyMatch(l -> l.name.equalsIgnoreCase(name));
        c.saveLook(name);
        keptName = "";
        page = (c.savedLooks.size() - 1) / PER_PAGE;           // show the page the new look landed on
        setStatus((replaced ? "Updated \"" : "Saved \"") + name + "\"", 0xFFB9F2C4);
        rebuild();
    }

    private void load(WingConfig.Look look) {
        WingConfig c = WingConfig.get();
        look.applyTo(c);
        c.save();
        armedDelete = null;
        setStatus("Loaded \"" + look.name + "\"", 0xFFB9F2C4);
        rebuild();
    }

    private void delete(String name) {
        if (!name.equals(armedDelete)) {                       // first click: ask
            armedDelete = name;
            rebuild();
            return;
        }
        WingConfig c = WingConfig.get();
        c.savedLooks.removeIf(l -> l.name.equals(name));
        c.save();
        armedDelete = null;
        setStatus("Deleted \"" + name + "\"", 0xFFFFD29C);
        rebuild();
    }

    private void setStatus(String s, int color) {
        status = s;
        statusColor = color;
    }

    private void rebuild() {
        this.clearWidgets();
        this.init();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        int top = Math.max(40, this.height / 2 - 100);
        String t = "My presets";
        g.text(this.font, t, this.width / 2 - this.font.width(t) / 2, top - 26, 0xFFE4DCFF);
        String sub = "Saves colours, skin, size, thickness, pose, feathers and motion";
        g.text(this.font, sub, this.width / 2 - this.font.width(sub) / 2, top - 14, 0xFF9C93C0);
        if (WingConfig.get().savedLooks.isEmpty()) {
            String e = "No saved presets yet";
            g.text(this.font, e, this.width / 2 - this.font.width(e) / 2, top + 38, 0xFF8A8A99);
        }
        if (!status.isEmpty()) g.text(this.font, status, this.width / 2 - this.font.width(status) / 2, this.height - 44, statusColor);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parent);
    }
}
