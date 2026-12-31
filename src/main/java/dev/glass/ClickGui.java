package dev.glass;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Left click toggles a module, right click opens its settings. */
public class ClickGui extends Screen {
    private static final float W = 200, SW = 180, H = 232, GAP = 8;
    private static String category = "Combat";
    private float open, sideAnim, scroll, scrollAnim, setScroll, tabX = -1;
    private boolean closing;
    private Module selected, shown;
    private Setting dragging;
    private long last = System.nanoTime();
    // Current window transform, used to map the mouse back into GUI space.
    private float ox, oy, sc = 1;

    public ClickGui() { super(Text.literal("Glass Client")); }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        open = Draw.approach(open, closing ? 0 : 1, closing ? 17 : 11, dt);
        if (closing && open < 0.03f) {
            client.setScreen(null);
            return;
        }
        sideAnim = Draw.approach(sideAnim, selected != null ? 1 : 0, 13, dt);
        scrollAnim = Draw.approach(scrollAnim, scroll, 18, dt);

        // Ease-out-back gives a small liquid overshoot when opening.
        float t = open - 1;
        float back = closing ? open : 1 + 2.4f * t * t * t + 1.4f * t * t;
        float total = W + (SW + GAP) * sideAnim;
        sc = (0.8f + 0.2f * back) * Math.min(1, Math.min(width / (W + SW + GAP + 10), height / (H + 10)));
        ox = width / 2f - total * sc / 2;
        oy = height / 2f - H * sc / 2 + (1 - open) * 18;
        float mx = (mouseX - ox) / sc, my = (mouseY - oy) / sc;

        c.getMatrices().pushMatrix();
        c.getMatrices().translate(ox, oy);
        c.getMatrices().scale(sc, sc);
        Draw.alpha = Math.min(1, open);
        float opacity = Modules.THEME.num("Glass opacity"), r = Draw.radius();

        Draw.glass(c, 0, 0, W, H, r, opacity);
        Draw.text(c, "Glass Client", 12, 10, 0xFFFFFF, 1);
        Draw.text(c, "1.21.11", W - 12 - Draw.width("1.21.11"), 10, 0xAAB0C0, 1);

        float tabW = (W - 16) / Modules.CATEGORIES.length;
        for (int i = 0; i < Modules.CATEGORIES.length; i++) {
            if (Modules.CATEGORIES[i].equals(category)) {
                float goal = 8 + i * tabW;
                tabX = tabX < 0 ? goal : Draw.approach(tabX, goal, 16, dt);
            }
        }
        Draw.rect(c, tabX, 25, tabW, 17, 8, Draw.color(Draw.accent(), 0.55f));
        for (int i = 0; i < Modules.CATEGORIES.length; i++) {
            String s = Modules.CATEGORIES[i];
            Draw.text(c, s, 8 + i * tabW + (tabW - Draw.width(s)) / 2, 29.5f, 0xFFFFFF, 1);
        }

        c.enableScissor(0, 46, (int) W, (int) H - 6);
        float y = 48 - scrollAnim;
        for (Module m : Modules.ALL) {
            if (!m.category.equals(category)) continue;
            boolean hover = inside(mx, my, 8, y, W - 16, 26) && my > 46 && my < H - 6;
            m.hoverAnim = Draw.approach(m.hoverAnim, hover ? 1 : 0, 15, dt);
            m.toggleAnim = Draw.approach(m.toggleAnim, m.enabled ? 1 : 0, 14, dt);
            Draw.rect(c, 8, y, W - 16, 26, Math.min(r, 9), Draw.color(0xFFFFFF, 0.07f + 0.08f * m.hoverAnim));
            if (m == selected) Draw.rect(c, 11, y + 7, 2, 12, 1, Draw.color(Draw.accent(), 1));
            Draw.text(c, m.name, 18 + m.hoverAnim * 2, y + 9, 0xFFFFFF, 0.65f + 0.35f * m.toggleAnim);
            if (m != Modules.THEME) pill(c, W - 38, y + 7, m.toggleAnim);
            y += 30;
        }
        c.disableScissor();

        if (sideAnim > 0.02f && shown != null) {
            float base = Draw.alpha;
            Draw.alpha = base * sideAnim;
            float x = W + GAP - (1 - sideAnim) * 24;
            Draw.glass(c, x, 0, SW, H, r, opacity);
            Draw.text(c, shown.name, x + 12, 10, Draw.accent(), 1);
            c.enableScissor((int) x, 26, (int) (x + SW), (int) H - 6);
            float sy = 28 - setScroll;
            for (Setting s : shown.settings) {
                if (dragging == s) drag(s, mx);
                setting(c, s, x + 12, sy, dt);
                sy += 26;
            }
            if (shown.settings.isEmpty()) Draw.text(c, "No settings", x + 12, sy, 0xAAB0C0, 1);
            c.disableScissor();
            Draw.alpha = base;
        }
        Draw.alpha = 1;
        c.getMatrices().popMatrix();
    }

    private void pill(DrawContext c, float x, float y, float on) {
        Draw.rect(c, x, y, 22, 12, 6, Draw.color(Draw.mix(0x555A68, Draw.accent(), on), 0.95f));
        Draw.rect(c, x + 2 + 10 * on, y + 2, 8, 8, 4, Draw.color(0xFFFFFF, 1));
    }

    private void setting(DrawContext c, Setting s, float x, float y, float dt) {
        float w = SW - 24;
        Draw.text(c, s.name, x, y + 2, 0xFFFFFF, 0.9f);
        switch (s.type) {
            case TOGGLE -> {
                s.anim = Draw.approach(s.anim, s.value, 14, dt);
                pill(c, x + w - 22, y, s.anim);
            }
            case CHOICE -> {
                String v = "< " + s.choice() + " >";
                Draw.text(c, v, x + w - Draw.width(v), y + 2, Draw.accent(), 1);
            }
            default -> {
                String v = s.step >= 1 ? String.valueOf((int) s.value) : String.format("%.2f", s.value);
                Draw.text(c, v, x + w - Draw.width(v), y + 2, 0xAAB0C0, 1);
                s.anim = Draw.approach(s.anim, (s.value - s.min) / (s.max - s.min), 20, dt);
                if (s.type == Setting.Type.HUE) {
                    for (int i = 0; i < 36; i++)
                        Draw.rect(c, x + i * w / 36, y + 15, w / 36 + 0.5f, 4, 0, Draw.color(Draw.hsb(i * 10, 0.65f, 1), 1));
                } else {
                    Draw.rect(c, x, y + 15, w, 4, 2, Draw.color(0xFFFFFF, 0.15f));
                    Draw.rect(c, x, y + 15, w * s.anim, 4, 2, Draw.color(Draw.accent(), 1));
                }
                Draw.rect(c, x + w * s.anim - 4, y + 13, 8, 8, 4, Draw.color(0xFFFFFF, 1));
            }
        }
    }

    private void drag(Setting s, float mx) {
        float x = W + GAP + 12, w = SW - 24;
        s.set(s.min + (s.max - s.min) * Math.max(0, Math.min(1, (mx - x) / w)));
    }

    private static boolean inside(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closing) return true;
        float mx = ((float) click.x() - ox) / sc, my = ((float) click.y() - oy) / sc;
        int button = click.button();

        float tabW = (W - 16) / Modules.CATEGORIES.length;
        if (inside(mx, my, 8, 25, W - 16, 17)) {
            category = Modules.CATEGORIES[Math.min(Modules.CATEGORIES.length - 1, (int) ((mx - 8) / tabW))];
            scroll = scrollAnim = 0;
            selected = null;
            return true;
        }
        if (mx >= 0 && mx <= W && my > 46 && my < H - 6) {
            float y = 48 - scrollAnim;
            for (Module m : Modules.ALL) {
                if (!m.category.equals(category)) continue;
                if (inside(mx, my, 8, y, W - 16, 26)) {
                    if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && m != Modules.THEME) m.enabled = !m.enabled;
                    else {
                        selected = selected == m ? null : m;
                        if (selected != null) { shown = m; setScroll = 0; }
                    }
                    return true;
                }
                y += 30;
            }
        }
        if (selected != null && mx > W + GAP && my > 26 && my < H - 6) {
            float sy = 28 - setScroll;
            for (Setting s : selected.settings) {
                if (inside(mx, my, W + GAP, sy - 2, SW, 25)) {
                    switch (s.type) {
                        case TOGGLE -> s.value = s.on() ? 0 : 1;
                        case CHOICE -> s.value = (s.value + (button == 1 ? s.options.length - 1 : 1)) % s.options.length;
                        default -> { dragging = s; drag(s, mx); }
                    }
                    return true;
                }
                sy += 26;
            }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        float mx = ((float) x - ox) / sc;
        if (mx > W && selected != null) {
            float max = Math.max(0, selected.settings.size() * 26 - (H - 36));
            setScroll = Math.max(0, Math.min(max, setScroll - (float) vertical * 26));
        } else {
            long n = Modules.ALL.stream().filter(m -> m.category.equals(category)).count();
            float max = Math.max(0, n * 30 - (H - 54));
            scroll = Math.max(0, Math.min(max, scroll - (float) vertical * 30));
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE || GlassClient.openKey.matchesKey(input)) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    /** Plays the closing animation; render() removes the screen when it finishes. */
    @Override
    public void close() { closing = true; }

    @Override
    public void removed() { Modules.save(); }
}
