package infinityitemeditor.gui.style;

import infinityitemeditor.config.Config;

import java.util.List;

public final class StyleManager {
    private static final List<Style> STYLES = List.of(new StyleVanilla(), new StyleSpectrum(), new StyleModern());

    private StyleManager() {
    }

    public static Style get() {
        int index = Config.get().activeStyle;
        if (index < 0 || index >= STYLES.size()) index = 0;
        return STYLES.get(index);
    }

    public static void next() {
        Config config = Config.get();
        config.activeStyle = (config.activeStyle + 1) % STYLES.size();
        config.save();
    }
}
