package dev.glass;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class Hud {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static AbstractClientPlayerEntity target;
    private static long lastFrame = System.nanoTime(), lastSeen;
    private static float hudAnim, espAnim, healthAnim, trailHealth, time;

    public static void render(DrawContext c, RenderTickCounter counter) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        time += dt;
        if (mc.player == null || mc.world == null || mc.options.hudHidden) return;
        float td = counter.getTickProgress(false);

        AbstractClientPlayerEntity hovered = hovered(td);
        if (hovered != null) {
            if (hovered != target) healthAnim = trailHealth = hovered.getHealth();
            target = hovered;
            lastSeen = now;
        }
        if (target != null && (target.isRemoved() || !target.isAlive() || target.isInvisible())) target = null;

        boolean showHud = target != null && (now - lastSeen) / 1e9f <= Modules.TARGET_HUD.num("Linger (s)");
        hudAnim = Draw.approach(hudAnim, showHud && Modules.TARGET_HUD.enabled ? 1 : 0, 12, dt);
        espAnim = Draw.approach(espAnim, hovered != null && Modules.TARGET_ESP.enabled ? 1 : 0, 9, dt);

        if (target != null && espAnim > 0.02f) esp(c, td);
        if (target != null && hudAnim > 0.02f) targetHud(c, dt);
        Draw.alpha = 1;

        if (Modules.WATERMARK.enabled) panel(c, Modules.WATERMARK, List.of("Glass Client"));
        if (Modules.INFO.enabled) info(c);
        if (Modules.ARMOR.enabled) armor(c);
        if (Modules.KEYS.enabled) keys(c);
        moduleList(c, dt);
    }

    /** The player under the crosshair. Blocks stop the ray, so it never works through walls. */
    private static AbstractClientPlayerEntity hovered(float td) {
        double range = Modules.TARGET_HUD.num("Range");
        Vec3d start = mc.player.getCameraPosVec(td);
        Vec3d end = start.add(mc.player.getRotationVec(td).multiply(range));
        double best = mc.player.raycast(range, td, false).getPos().squaredDistanceTo(start);
        AbstractClientPlayerEntity found = null;
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || p.isInvisible() || p.isSpectator() || !p.isAlive()) continue;
            var hit = p.getBoundingBox().expand(0.1).raycast(start, end);
            if (hit.isPresent() && hit.get().squaredDistanceTo(start) < best) {
                best = hit.get().squaredDistanceTo(start);
                found = p;
            }
        }
        return found;
    }

    /** Pushes a matrix at the module's position, kept fully on screen. */
    private static void begin(DrawContext c, Module m, float w, float h, float extra) {
        float s = m.num("Scale") * extra;
        float x = Math.min(m.num("X %") / 100 * c.getScaledWindowWidth(), c.getScaledWindowWidth() - w * s);
        float y = Math.min(m.num("Y %") / 100 * c.getScaledWindowHeight(), c.getScaledWindowHeight() - h * s);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.getMatrices().scale(s, s);
    }

    private static void end(DrawContext c) { c.getMatrices().popMatrix(); }

    private static float opacity() { return Modules.THEME.num("Glass opacity"); }

    private static void targetHud(DrawContext c, float dt) {
        Module m = Modules.TARGET_HUD;
        healthAnim = Draw.approach(healthAnim, target.getHealth(), 14, dt);
        trailHealth = Draw.approach(trailHealth, target.getHealth(), 3, dt);
        Draw.alpha = hudAnim;
        float w = 176, h = 74;
        begin(c, m, w, h, 0.85f + 0.15f * hudAnim);
        Draw.glass(c, 0, 0, w, h, Draw.radius(), opacity());

        int tx = 8;
        if (m.is("Head") && hudAnim > 0.6f) {
            PlayerSkinDrawer.draw(c, target.getSkin(), 8, 8, 28);
            tx = 42;
        }
        String name = mc.textRenderer.trimToWidth(target.getName().getString(), (int) w - tx - 8);
        Draw.text(c, name, tx, 9, 0xFFFFFF, 1);
        float total = target.getHealth() + target.getAbsorptionAmount();
        Draw.text(c, String.format("%.1f HP  %.1fm", total, mc.player.distanceTo(target)), tx, 20, 0xC8CCDA, 1);

        float bw = w - tx - 8, max = Math.max(1, target.getMaxHealth());
        float hp = Math.max(0, Math.min(1, healthAnim / max));
        int col = Draw.hsb(hp * 115, 0.65f, 1);
        Draw.rect(c, tx, 31, bw, 5, 2.5f, Draw.color(0x000000, 0.4f));
        Draw.rect(c, tx, 31, bw * Math.min(1, trailHealth / max), 5, 2.5f, Draw.color(0xFFFFFF, 0.45f));
        Draw.rect(c, tx, 31, bw * hp, 5, 2.5f, Draw.color(col, 1));
        float abs = Math.min(1, target.getAbsorptionAmount() / max);
        if (abs > 0) Draw.rect(c, tx, 31, bw * abs, 2, 1, Draw.color(0xFFD54A, 1));

        List<ItemStack> stacks = new ArrayList<>();
        if (m.is("Armor")) {
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
                stacks.add(target.getEquippedStack(slot));
        }
        if (m.is("Held items")) {
            stacks.add(target.getMainHandStack());
            stacks.add(target.getOffHandStack());
        }
        float ix = 8;
        for (ItemStack stack : stacks) {
            slot(c, stack, ix, 43);
            ix += 27;
        }
        end(c);
        Draw.alpha = 1;
    }

    /** Item on a glass tile, with its remaining durability underneath. */
    private static void slot(DrawContext c, ItemStack stack, float x, float y) {
        Draw.rect(c, x, y, 24, 27, 5, Draw.color(0xFFFFFF, 0.08f));
        if (stack.isEmpty() || Draw.alpha < 0.6f) return;
        int ix = (int) x + 4, iy = (int) y + 1;
        c.drawItem(stack, ix, iy);
        c.drawStackOverlay(mc.textRenderer, stack, ix, iy);
        if (!stack.isDamageable()) return;
        float left = 1 - stack.getDamage() / (float) stack.getMaxDamage();
        String pct = Math.round(left * 100) + "%";
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x + 12, y + 19);
        c.getMatrices().scale(0.7f, 0.7f);
        Draw.text(c, pct, -Draw.width(pct) / 2f, 0, Draw.hsb(left * 115, 0.6f, 1), 1);
        c.getMatrices().popMatrix();
    }

    // ---------- Target ESP ----------

    private static void esp(DrawContext c, float td) {
        Module m = Modules.TARGET_ESP;
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d base = target.getLerpedPos(td);
        double depth = base.add(0, 1, 0).distanceTo(cam.getCameraPos());
        float h = target.getHeight(), t = time * m.num("Speed"), size = m.num("Size");
        int trail = (int) m.num("Trail"), count = (int) m.num("Count");
        String style = m.mode("Style");
        int color = Draw.hsb(m.num("Color"), 0.65f, 1);

        for (int g = 0; g < count; g++) {
            double phase = g * Math.PI * 2 / count;
            for (int i = trail - 1; i >= 0; i--) {
                float fade = 1 - i / (float) trail;
                double p = t - i * 0.035;
                double a = p * 2.6 + phase, radius = 0.75, yy;
                switch (style) {
                    case "Halo" -> yy = h + 0.3 + Math.sin(a * 2) * 0.05;
                    case "Helix" -> {
                        double k = ((p * 0.45 + g / (double) count) % 1 + 1) % 1;
                        yy = k * h;
                        a = k * Math.PI * 5 + phase + t;
                        radius = 0.6;
                    }
                    case "Sparks" -> {
                        double k = ((p * 0.7 + g * 0.37) % 1 + 1) % 1;
                        a = phase + g + Math.floor(p * 0.7 + g * 0.37) * 2.4;
                        radius = 0.2 + k * 1.1;
                        yy = h * 0.5 + Math.sin(k * Math.PI) * 0.8 - k * 0.3;
                    }
                    default -> yy = h * 0.5 + Math.sin(p * 1.7 + phase * 2) * h * 0.4;
                }
                // Smoke drifts and swells toward the end of the trail.
                double drift = (1 - fade) * 0.12;
                Vec3d pos = base.add(Math.cos(a) * radius + Math.sin(i * 1.3 + t * 5) * drift,
                        yy + drift + Math.cos(i * 0.9 + t * 4) * drift,
                        Math.sin(a) * radius);
                double[] sp = project(c, cam, pos);
                if (sp == null) continue;
                float px = (float) sp[0], py = (float) sp[1];
                float r = (float) Math.min(14, sp[2] * 0.07 * size * (0.4 + 0.6 * fade));
                // Dim points behind the player so the orbit reads as 3D.
                Draw.alpha = espAnim * (pos.distanceTo(cam.getCameraPos()) > depth ? 0.45f : 1);
                dot(c, px, py, r * 2.4f * (1.5f - 0.5f * fade), color, 0.07f * fade);
                dot(c, px, py, r * 1.3f, color, 0.22f * fade);
                dot(c, px, py, r * 0.6f, Draw.mix(color, 0xFFFFFF, 0.6f * fade), 0.9f * fade * fade);
            }
        }
        Draw.alpha = 1;
    }

    private static void dot(DrawContext c, float x, float y, float r, int rgb, float a) {
        Draw.rect(c, x - r, y - r, r * 2, r * 2, r, Draw.color(rgb, a));
    }

    /** World position to screen: {x, y, pixels per block}, or null when behind the camera. */
    private static double[] project(DrawContext c, Camera cam, Vec3d pos) {
        Vec3d d = pos.subtract(cam.getCameraPos());
        double yaw = Math.toRadians(cam.getYaw()), pitch = Math.toRadians(cam.getPitch());
        Vec3d forward = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3d up = right.crossProduct(forward);
        double f = d.dotProduct(forward);
        if (f < 0.2) return null;
        double focal = c.getScaledWindowHeight() / 2.0 / Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2);
        return new double[]{c.getScaledWindowWidth() / 2.0 + d.dotProduct(right) / f * focal,
                c.getScaledWindowHeight() / 2.0 - d.dotProduct(up) / f * focal, focal / f};
    }

    // ---------- Other HUD ----------

    private static void panel(DrawContext c, Module m, List<String> lines) {
        float w = 14;
        for (String s : lines) w = Math.max(w, Draw.width(s) + 14);
        float h = lines.size() * 11 + 7;
        begin(c, m, w, h, 1);
        Draw.glass(c, 0, 0, w, h, Math.min(Draw.radius(), 8), opacity());
        for (int i = 0; i < lines.size(); i++)
            Draw.text(c, lines.get(i), 7, 5 + i * 11, m == Modules.WATERMARK ? Draw.accent() : 0xFFFFFF, 1);
        end(c);
    }

    private static void info(DrawContext c) {
        Module m = Modules.INFO;
        List<String> lines = new ArrayList<>();
        if (m.is("FPS")) lines.add("FPS " + mc.getCurrentFps());
        PlayerListEntry e = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        if (m.is("Ping") && e != null) lines.add("Ping " + e.getLatency() + "ms");
        if (m.is("Coords")) lines.add(String.format("XYZ %d %d %d", mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()));
        if (!lines.isEmpty()) panel(c, m, lines);
    }

    private static void armor(DrawContext c) {
        float w = 114, h = 35;
        begin(c, Modules.ARMOR, w, h, 1);
        Draw.glass(c, 0, 0, w, h, Math.min(Draw.radius(), 9), opacity());
        float x = 4;
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            slot(c, mc.player.getEquippedStack(s), x, 4);
            x += 27;
        }
        end(c);
    }

    private static void keys(DrawContext c) {
        var o = mc.options;
        begin(c, Modules.KEYS, 62, 62, 1);
        key(c, "W", 21, 0, 20, o.forwardKey.isPressed());
        key(c, "A", 0, 21, 20, o.leftKey.isPressed());
        key(c, "S", 21, 21, 20, o.backKey.isPressed());
        key(c, "D", 42, 21, 20, o.rightKey.isPressed());
        key(c, "LMB", 0, 42, 30.5f, o.attackKey.isPressed());
        key(c, "RMB", 31.5f, 42, 30.5f, o.useKey.isPressed());
        end(c);
    }

    private static void key(DrawContext c, String s, float x, float y, float w, boolean down) {
        Draw.glass(c, x, y, w, 20, 5, opacity());
        if (down) Draw.rect(c, x, y, w, 20, 5, Draw.color(Draw.accent(), 0.65f));
        Draw.text(c, s, x + (w - Draw.width(s)) / 2, y + 6, 0xFFFFFF, 1);
    }

    private static void moduleList(DrawContext c, float dt) {
        Module m = Modules.LIST;
        List<Module> list = new ArrayList<>();
        for (Module x : Modules.ALL) {
            if (x == Modules.THEME) continue;
            x.listAnim = Draw.approach(x.listAnim, x.enabled && m.enabled ? 1 : 0, 11, dt);
            if (x.listAnim > 0.02f) list.add(x);
        }
        list.sort(Comparator.comparingInt((Module x) -> -Draw.width(x.name)));
        float s = m.num("Scale");
        boolean right = m.mode("Side").equals("Right");
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(right ? c.getScaledWindowWidth() - 3 : 3, m.num("Y %") / 100 * c.getScaledWindowHeight());
        c.getMatrices().scale(s, s);
        float y = 0;
        int i = 0;
        for (Module x : list) {
            float w = Draw.width(x.name) + 12;
            float slide = (1 - x.listAnim) * (w + 8);
            float px = right ? -w + slide : -slide;
            int col = switch (m.mode("Colors")) {
                case "Gradient" -> Draw.mix(Draw.hsb(m.num("Color A"), 0.6f, 1), Draw.hsb(m.num("Color B"), 0.6f, 1),
                        (float) (Math.sin(time * 2 + i * 0.5) + 1) / 2);
                case "Rainbow" -> Draw.hsb(time * 70 + i * 18, 0.55f, 1);
                case "White" -> 0xFFFFFF;
                default -> Draw.accent();
            };
            Draw.alpha = x.listAnim;
            if (m.is("Background")) Draw.glass(c, px, y, w, 14, m.num("Roundness"), m.num("Opacity"));
            if (m.is("Accent bar")) Draw.rect(c, right ? px + w - 3 : px + 1, y + 3, 2, 8, 1, Draw.color(col, 1));
            Draw.text(c, x.name, px + 6, y + 3, col, 1);
            y += (14 + m.num("Spacing")) * x.listAnim;
            i++;
        }
        Draw.alpha = 1;
        c.getMatrices().popMatrix();
    }

    public static void crosshair(DrawContext c) {
        if (mc.options.hudHidden || !mc.options.getPerspective().isFirstPerson()) return;
        Module m = Modules.CROSSHAIR;
        float cx = c.getScaledWindowWidth() / 2f, cy = c.getScaledWindowHeight() / 2f;
        float len = m.num("Length"), gap = m.num("Gap"), th = m.num("Thickness");
        int col = Draw.color(Draw.hsb(m.num("Color"), 0.7f, 1), 1);
        Draw.rect(c, cx - gap - len, cy - th / 2, len, th, th / 2, col);
        Draw.rect(c, cx + gap, cy - th / 2, len, th, th / 2, col);
        Draw.rect(c, cx - th / 2, cy - gap - len, th, len, th / 2, col);
        Draw.rect(c, cx - th / 2, cy + gap, th, len, th / 2, col);
        if (m.is("Dot")) Draw.rect(c, cx - th / 2, cy - th / 2, th, th, th / 2, col);
    }
}
