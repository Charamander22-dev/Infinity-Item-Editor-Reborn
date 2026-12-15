package infinityitemeditor.render;

import infinityitemeditor.util.Color;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Shared state for the Spectrum Shield mixins. */
public final class SpectrumShield {
    /** True while a Spectrum Shield's patterns are being submitted on this thread. */
    public static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private SpectrumShield() {
    }

    /** As in the original: the shield's name contains "Spectrum", "Creative" or "Chroma". */
    public static boolean isSpectrum(DataComponentMap components) {
        if (components == null) return false;
        return matches(components.get(DataComponents.CUSTOM_NAME)) || matches(components.get(DataComponents.ITEM_NAME));
    }

    private static boolean matches(Component name) {
        if (name == null) return false;
        String s = name.getString();
        return s.contains("Spectrum") || s.contains("Creative") || s.contains("Chroma");
    }

    /** The current rainbow color, one full cycle every 50 seconds as in the original. */
    public static int color() {
        float hue = (Util.getMillis() % 50000L) / 50000f;
        return 0xFF000000 | Color.HSBtoRGB(hue, 1f, 1f);
    }
}
