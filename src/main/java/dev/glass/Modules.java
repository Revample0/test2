package dev.glass;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static dev.glass.Setting.*;

public final class Modules {
    public static final List<Module> ALL = new ArrayList<>();
    public static final String[] CATEGORIES = {"Combat", "HUD", "Player", "Theme"};

    private static Module add(Module m) { ALL.add(m); return m; }
    private static Setting x(float v) { return slider("X %", v, 0, 100, 0.5f); }
    private static Setting y(float v) { return slider("Y %", v, 0, 100, 0.5f); }
    private static Setting scale() { return slider("Scale", 1, 0.5f, 2, 0.05f); }

    public static final Module TARGET_HUD = add(new Module("Target HUD", "Combat", true,
            x(58), y(58), scale(), slider("Range", 24, 3, 64, 1), slider("Linger (s)", 1.5f, 0, 5, 0.1f),
            toggle("Head", true), toggle("Armor", true), toggle("Held items", true)));
    public static final Module TARGET_ESP = add(new Module("Target ESP", "Combat", true,
            choice("Style", "Ghosts", "Halo", "Helix", "Sparks"), hue("Color", 265),
            slider("Speed", 1, 0.2f, 3, 0.1f), slider("Size", 1, 0.4f, 2.5f, 0.1f),
            slider("Trail", 22, 6, 40, 1), slider("Count", 3, 1, 6, 1)));
    public static final Module LIST = add(new Module("Module List", "HUD", true,
            choice("Colors", "Theme", "Gradient", "Rainbow", "White"), hue("Color A", 265), hue("Color B", 190),
            choice("Side", "Right", "Left"), toggle("Background", true), toggle("Accent bar", true),
            slider("Opacity", 0.55f, 0, 1, 0.05f), slider("Roundness", 5, 0, 7, 0.5f),
            slider("Spacing", 2, 0, 6, 0.5f), scale(), y(2)));
    public static final Module WATERMARK = add(new Module("Watermark", "HUD", true, x(1), y(2), scale()));
    public static final Module INFO = add(new Module("Info", "HUD", true,
            x(1), y(10), scale(), toggle("FPS", true), toggle("Ping", true), toggle("Coords", true)));
    public static final Module ARMOR = add(new Module("Armor HUD", "HUD", true, x(64), y(82), scale()));
    public static final Module KEYS = add(new Module("Keystrokes", "HUD", false, x(1), y(60), scale()));
    public static final Module CROSSHAIR = add(new Module("Crosshair", "Player", false,
            hue("Color", 265), slider("Length", 4, 1, 12, 1), slider("Gap", 3, 0, 10, 1),
            slider("Thickness", 1, 1, 4, 1), toggle("Dot", true)));
    public static final Module SPRINT = add(new Module("Toggle Sprint", "Player", false));
    public static final Module THEME = add(new Module("Glass Theme", "Theme", true,
            hue("Accent", 265), slider("Glass opacity", 0.5f, 0.15f, 0.9f, 0.05f),
            slider("Corner radius", 10, 0, 16, 1), slider("Anim speed", 1, 0.4f, 2.5f, 0.1f),
            toggle("Light glass", false)));

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("glassclient.json"); }

    public static void save() {
        JsonObject root = new JsonObject();
        for (Module m : ALL) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.enabled);
            for (Setting s : m.settings) o.addProperty(s.name, s.value);
            root.add(m.name, o);
        }
        try { Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(root)); }
        catch (Exception e) { System.err.println("[glassclient] save failed: " + e); }
    }

    public static void load() {
        if (!Files.exists(file())) return;
        try {
            JsonObject root = new Gson().fromJson(Files.readString(file()), JsonObject.class);
            for (Module m : ALL) {
                JsonObject o = root.getAsJsonObject(m.name);
                if (o == null) continue;
                if (o.has("enabled")) m.enabled = o.get("enabled").getAsBoolean();
                for (Setting s : m.settings) if (o.has(s.name)) s.set(o.get(s.name).getAsFloat());
            }
        } catch (Exception e) { System.err.println("[glassclient] load failed: " + e); }
    }
}
