package infinityitemeditor.gui;

import infinityitemeditor.compat.McCompat;
import infinityitemeditor.config.Config;
import infinityitemeditor.core.TextFormat;
import infinityitemeditor.gui.widget.FormatPalette;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.client.input.CharacterEvent;

/**
 * The original's color helper on vanilla text screens (signs, books, world name, server name):
 * a row of color and format codes; clicking one types a section sign and the code into the
 * focused text, without taking the focus away from it.
 * <p>
 * World and server names are local and keep the codes. Signs and books go to the server,
 * which may strip them.
 */
public final class VanillaColorHelper {
    private VanillaColorHelper() {
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (!Config.get().colorHelperOnVanillaScreens || !applies(screen)) return;
            McCompat.afterExtract(screen, (s, g, mouseX, mouseY) -> FormatPalette.draw(g, x(s), y(s), mouseX, mouseY, '§'));
            ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
                ChatFormatting f = FormatPalette.codeAt(x(s), y(s), event.x(), event.y());
                if (f == null) return true;
                s.charTyped(new CharacterEvent('§'));
                s.charTyped(new CharacterEvent(TextFormat.codeChar(f)));
                return false;
            });
        });
    }

    private static boolean applies(Screen screen) {
        return screen instanceof AbstractSignEditScreen || screen instanceof BookEditScreen
                || screen instanceof EditWorldScreen || screen instanceof ManageServerScreen;
    }

    private static int x(Screen s) {
        return s.width - 8 - FormatPalette.width();
    }

    private static int y(Screen s) {
        return s.height - 40;
    }
}
