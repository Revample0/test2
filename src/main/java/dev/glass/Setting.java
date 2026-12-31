package dev.glass;

/** One editable value. Toggles use 0/1, choices store the option index. */
public class Setting {
    public enum Type { TOGGLE, SLIDER, CHOICE, HUE }

    public final String name;
    public final Type type;
    public final float min, max, step;
    public final String[] options;
    public float value;
    float anim;

    private Setting(String name, Type type, float value, float min, float max, float step, String... options) {
        this.name = name; this.type = type; this.value = value;
        this.min = min; this.max = max; this.step = step; this.options = options;
    }

    static Setting toggle(String n, boolean v) { return new Setting(n, Type.TOGGLE, v ? 1 : 0, 0, 1, 1); }
    static Setting slider(String n, float v, float min, float max, float step) { return new Setting(n, Type.SLIDER, v, min, max, step); }
    static Setting hue(String n, float v) { return new Setting(n, Type.HUE, v, 0, 360, 1); }
    static Setting choice(String n, String... o) { return new Setting(n, Type.CHOICE, 0, 0, o.length - 1, 1, o); }

    public boolean on() { return value > 0.5f; }
    public String choice() { return options[(int) value]; }

    public void set(float v) {
        value = Math.max(min, Math.min(max, Math.round(v / step) * step));
    }
}
