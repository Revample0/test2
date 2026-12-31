package dev.glass;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class GlassClient implements ClientModInitializer {
    public static KeyBinding openKey;

    @Override
    public void onInitializeClient() {
        Modules.load();
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("glassclient", "main"));
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.glassclient.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (openKey.wasPressed()) {
                if (mc.currentScreen == null) mc.setScreen(new ClickGui());
            }
            if (Modules.SPRINT.enabled && mc.player != null && mc.currentScreen == null
                    && mc.options.forwardKey.isPressed()) {
                mc.options.sprintKey.setPressed(true);
            }
        });

        HudElementRegistry.addLast(Identifier.of("glassclient", "hud"), Hud::render);
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (ctx, counter) -> {
            if (Modules.CROSSHAIR.enabled) Hud.crosshair(ctx);
            else vanilla.render(ctx, counter);
        });
    }
}
