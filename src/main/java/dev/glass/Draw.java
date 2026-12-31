package dev.glass;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Rounded and glass shapes, drawn at real screen pixels so corners stay smooth at any GUI scale. */
public final class Draw {
    /** Multiplied into every color, used for fades. */
    public static float alpha = 1;

    public static int color(int rgb, float a) {
        int v = Math.round(Math.max(0, Math.min(1, a * alpha)) * 255);
        return (v << 24) | (rgb & 0xFFFFFF);
    }

    public static int hsb(float hue, float sat, float bri) {
        return java.awt.Color.HSBtoRGB((hue % 360) / 360f, sat, bri) & 0xFFFFFF;
    }

    public static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    public static int accent() { return hsb(Modules.THEME.num("Accent"), 0.55f, 1); }
    public static float radius() { return Modules.THEME.num("Corner radius"); }

    private static int fade(int argb, float f) {
        return (Math.round((argb >>> 24) * f) << 24) | (argb & 0xFFFFFF);
    }

    /** Vertical gradient rounded rectangle with anti-aliased corners. */
    public static void round(DrawContext c, float x, float y, float w, float h, float r, int top, int bottom) {
        float s = (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
        int x0 = Math.round(x * s), y0 = Math.round(y * s);
        int pw = Math.round(w * s), ph = Math.round(h * s);
        if (pw <= 0 || ph <= 0) return;
        int pr = Math.max(0, Math.min(Math.round(r * s), Math.min(pw, ph) / 2));
        c.getMatrices().pushMatrix();
        c.getMatrices().scale(1 / s, 1 / s);
        for (int i = 0; i < pr; i++) {
            float dy = pr - i - 0.5f;
            float inset = pr - (float) Math.sqrt(pr * pr - dy * dy);
            int in = (int) Math.ceil(inset);
            float edge = in - inset;
            for (int row : new int[]{i, ph - 1 - i}) {
                int col = lerp(top, bottom, row / (float) ph);
                c.fill(x0 + in, y0 + row, x0 + pw - in, y0 + row + 1, col);
                if (in > 0) {
                    c.fill(x0 + in - 1, y0 + row, x0 + in, y0 + row + 1, fade(col, edge));
                    c.fill(x0 + pw - in, y0 + row, x0 + pw - in + 1, y0 + row + 1, fade(col, edge));
                }
            }
        }
        if (ph > pr * 2) {
            c.fillGradient(x0, y0 + pr, x0 + pw, y0 + ph - pr,
                    lerp(top, bottom, pr / (float) ph), lerp(top, bottom, 1 - pr / (float) ph));
        }
        c.getMatrices().popMatrix();
    }

    private static int lerp(int a, int b, float t) {
        int al = (int) ((a >>> 24) + ((b >>> 24) - (a >>> 24)) * t);
        return (al << 24) | mix(a, b, t);
    }

    public static void rect(DrawContext c, float x, float y, float w, float h, float r, int col) {
        round(c, x, y, w, h, r, col, col);
    }

    /** Liquid glass: soft shadow, bright rim, tinted body and a top sheen. */
    public static void glass(DrawContext c, float x, float y, float w, float h, float r, float opacity) {
        boolean light = Modules.THEME.is("Light glass");
        for (int i = 4; i >= 1; i--) rect(c, x - i, y - i + 2, w + i * 2, h + i * 2, r + i, color(0x000000, 0.04f));
        round(c, x, y, w, h, r, color(0xFFFFFF, 0.45f), color(mix(0xFFFFFF, accent(), 0.6f), 0.2f));
        int body = light ? 0x8C93A6 : 0x10131C;
        round(c, x + 0.6f, y + 0.6f, w - 1.2f, h - 1.2f, r - 0.6f,
                color(mix(body, 0xFFFFFF, 0.14f), opacity), color(mix(body, accent(), 0.1f), opacity));
        round(c, x + 2, y + 1, w - 4, Math.min(h * 0.4f, 18), r - 1, color(0xFFFFFF, 0.11f), color(0xFFFFFF, 0));
    }

    public static void text(DrawContext c, String s, float x, float y, int rgb, float a) {
        int col = color(rgb, a);
        if ((col >>> 24) < 8) return;
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.drawText(MinecraftClient.getInstance().textRenderer, s, 0, 0, col, true);
        c.getMatrices().popMatrix();
    }

    public static int width(String s) { return MinecraftClient.getInstance().textRenderer.getWidth(s); }

    /** Frame-rate independent easing. */
    public static float approach(float cur, float target, float speed, float dt) {
        float k = 1 - (float) Math.exp(-speed * Modules.THEME.num("Anim speed") * dt);
        return cur + (target - cur) * k;
    }
}
