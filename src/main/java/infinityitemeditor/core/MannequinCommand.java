package infinityitemeditor.core;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Writes a short /summon command for a mannequin. Only keys whose type is known are
 * compacted; everything else is written exactly as vanilla would.
 */
public final class MannequinCommand {
    private static final String SUMMON = "summon mannequin ~ ~ ~";
    private static final Set<String> FLAGS = Set.of("CustomNameVisible", "immovable", "hide_description",
            "Invulnerable", "NoGravity", "Glowing", "Silent", "Invisible");

    private MannequinCommand() {}

    /** The whole mannequin as one command, without the leading slash. */
    public static String single(CompoundTag tag) {
        Map<String, String> parts = parts(tag);
        return parts.isEmpty() ? SUMMON : SUMMON + " " + compound(parts);
    }

    private static Map<String, String> parts(CompoundTag tag) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String key : tag.keySet()) {
            Tag v = tag.get(key);
            if (FLAGS.contains(key) && v instanceof NumericTag n) {
                out.put(key, String.valueOf(n.intValue()));
            } else if (v instanceof StringTag s) {
                out.put(key, string(s.value()));
            } else if (key.equals("profile") && v instanceof CompoundTag p && p.size() == 1
                    && p.get("name") instanceof StringTag name) {
                out.put(key, string(name.value()));
            } else if (key.equals("Rotation") && v instanceof ListTag rot && rot.size() == 2) {
                float yaw = rot.getFloatOr(0, 0.0f);
                float pitch = rot.getFloatOr(1, 0.0f);
                // [0,0] is what a summoned entity gets anyway
                if (yaw != 0.0f || pitch != 0.0f) out.put(key, "[" + number(yaw) + "f," + number(pitch) + "f]");
            } else if ((key.equals("active_effects") || key.equals("attributes")) && v instanceof ListTag list) {
                List<String> entries = new ArrayList<>();
                for (int i = 0; i < list.size(); i++) entries.add(entry(list.getCompoundOrEmpty(i)));
                out.put(key, "[" + String.join(",", entries) + "]");
            } else if (key.equals("equipment") && v instanceof CompoundTag eq) {
                Map<String, String> slots = new LinkedHashMap<>();
                for (String slot : eq.keySet()) slots.put(slot, item(eq.get(slot)));
                out.put(key, compound(slots));
            } else {
                out.put(key, v.toString());
            }
        }
        return out;
    }

    /** One status effect or attribute. */
    private static String entry(CompoundTag e) {
        boolean particles = e.getBooleanOr("show_particles", true);
        Map<String, String> out = new LinkedHashMap<>();
        for (String key : e.keySet()) {
            Tag v = e.get(key);
            // Defaults: ambient is false, show_icon follows show_particles
            if (key.equals("ambient") && !e.getBooleanOr(key, false)) continue;
            if (key.equals("show_icon") && e.getBooleanOr(key, true) == particles) continue;
            if (key.equals("id") && v instanceof StringTag s) {
                out.put(key, string(shortId(s.value())));
            } else if (key.equals("base") && v instanceof NumericTag n) {
                out.put(key, number(n.doubleValue()));
            } else if (v instanceof NumericTag n && (key.equals("amplifier") || key.equals("duration")
                    || key.equals("ambient") || key.startsWith("show_"))) {
                // amplifier is stored as a byte: 128-255 must not be written as negative
                int i = key.equals("amplifier") ? n.intValue() & 0xFF : n.intValue();
                out.put(key, String.valueOf(i));
            } else {
                out.put(key, v.toString());
            }
        }
        return compound(out);
    }

    /** An equipment stack: only its id is shortened, so component types are untouched. */
    private static String item(Tag tag) {
        if (tag instanceof CompoundTag c && c.get("id") instanceof StringTag id) {
            CompoundTag copy = c.copy();
            copy.putString("id", shortId(id.value()));
            return copy.toString();
        }
        return tag.toString();
    }

    private static String compound(Map<String, String> parts) {
        StringBuilder sb = new StringBuilder("{");
        parts.forEach((k, v) -> {
            if (sb.length() > 1) sb.append(',');
            sb.append(k.matches("[A-Za-z_][A-Za-z0-9_]*") ? k : StringTag.quoteAndEscape(k)).append(':').append(v);
        });
        return sb.append('}').toString();
    }

    private static String shortId(String id) {
        return id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
    }

    /** Unquoted where SNBT reads it back as the same string. */
    private static String string(String s) {
        boolean bare = s.matches("[A-Za-z_][A-Za-z0-9_.+-]*")
                && !s.equalsIgnoreCase("true") && !s.equalsIgnoreCase("false");
        return bare ? s : StringTag.quoteAndEscape(s);
    }

    private static String number(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    private static String number(float f) {
        return f == Math.rint(f) ? String.valueOf((long) f) : String.valueOf(f);
    }
}
