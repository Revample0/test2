package dev.glass;

import java.util.ArrayList;
import java.util.List;

public class Module {
    public final String name, category;
    public final List<Setting> settings = new ArrayList<>();
    public boolean enabled;
    float toggleAnim, hoverAnim, listAnim;

    Module(String name, String category, boolean enabled, Setting... s) {
        this.name = name; this.category = category; this.enabled = enabled;
        settings.addAll(List.of(s));
    }

    public Setting get(String n) {
        for (Setting s : settings) if (s.name.equals(n)) return s;
        throw new IllegalArgumentException(n);
    }
    public float num(String n) { return get(n).value; }
    public boolean is(String n) { return get(n).on(); }
    public String mode(String n) { return get(n).choice(); }
}
