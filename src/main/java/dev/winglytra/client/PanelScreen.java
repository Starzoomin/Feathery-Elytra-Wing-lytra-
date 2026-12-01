package dev.winglytra.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

/**
 * Base for Wing-Lytra's custom screens.
 *
 * Everything is drawn and handled by ONE full-screen widget. Some clients (OneClient among them) only pass mouse and
 * keyboard input to a screen's widgets, never to the screen itself; going through a real widget means clicks, drags,
 * scrolling and typing work everywhere.
 *
 * The UI is also drawn one GUI step smaller than the game's GUI scale (scale 4 draws like 3, 3 like 2), so it stays
 * pixel-sharp but takes less of the screen. Subclasses work in "virtual" coordinates: vw x vh, mouse already scaled.
 */
abstract class PanelScreen extends Screen {
    protected float s = 1f;
    protected int vw, vh;
    private long lastFrame;

    protected PanelScreen(Component title) { super(title); }

    @Override
    protected final void init() {
        int gs = this.minecraft.getWindow().getGuiScale();
        s = gs >= 3 && smallUi() ? (gs - 1f) / gs : 1f;
        applyLook();
        vw = (int) (this.width / s);
        vh = (int) (this.height / s);
        layout();
        addRenderableWidget(new Surface());
    }

    /** Re-run the layout (after a page change, loading a look, coming back from another screen ...). */
    protected void relayout() {
        this.clearWidgets();
        this.init();
    }

    /** "Behind the panel": clear (the game shows through), dim, or blur (Minecraft's usual menu background). */
    protected String backdrop() { return "blur"; }

    @Override
    public void extractBackground(net.minecraft.client.gui.GuiGraphicsExtractor g, int mx, int my, float pt) {
        String b = backdrop();
        if (this.minecraft.level == null || "blur".equals(b)) { super.extractBackground(g, mx, my, pt); return; }   // title screen: keep the panorama
        if ("dim".equals(b)) g.fill(0, 0, this.width, this.height, 0x66000000);
    }

    /** Size setting: true = draw one GUI step smaller. */
    protected boolean smallUi() { return true; }
    /** Called every frame before drawing: hand the Looks settings (colour, style, sounds ...) to {@link Ui#apply}. */
    protected void applyLook() {}

    protected abstract void layout();
    protected abstract void draw(GuiGraphicsExtractor g, int mx, int my, float dt);
    protected void press(double mx, double my) {}
    protected void drag(double mx, double my) {}
    protected void release() {}
    protected boolean scrolled(double mx, double my, double amount) { return false; }
    protected boolean key(KeyEvent e) { return false; }
    protected boolean typed(CharacterEvent e) { return false; }

    private final class Surface extends AbstractWidget {
        Surface() { super(0, 0, PanelScreen.this.width, PanelScreen.this.height, Component.empty()); }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
            long now = System.nanoTime();
            float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1e9f);
            lastFrame = now;
            applyLook();
            g.pose().pushMatrix();
            g.pose().scale(s, s);
            draw(g, (int) (mx / s), (int) (my / s), dt);
            g.pose().popMatrix();
        }

        @Override public void onClick(MouseButtonEvent e, boolean doubleClick) { press(e.x() / s, e.y() / s); }
        @Override protected void onDrag(MouseButtonEvent e, double dx, double dy) { drag(e.x() / s, e.y() / s); }
        @Override public void onRelease(MouseButtonEvent e) { release(); }
        @Override public boolean mouseScrolled(double mx, double my, double sx, double sy) { return scrolled(mx / s, my / s, sy); }
        @Override public boolean keyPressed(KeyEvent e) { return key(e); }
        @Override public boolean charTyped(CharacterEvent e) { return typed(e); }
        @Override public void playDownSound(SoundManager m) {}          // the screens play their own sounds
        @Override protected void updateWidgetNarration(NarrationElementOutput out) {}
    }
}
