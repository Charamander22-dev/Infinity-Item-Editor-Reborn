package infinityitemeditor.gui.screen;

import infinityitemeditor.gui.ParentScreen;
import infinityitemeditor.gui.widget.ColorPicker;
import infinityitemeditor.gui.widget.FormatPalette;
import infinityitemeditor.gui.widget.NumberSlider;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.gui.widget.StyledCycle;
import infinityitemeditor.gui.widget.StyledToggle;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Every widget of the editor in one place, in the active style. */
public class AllWidgetsScreen extends ParentScreen {
    public AllWidgetsScreen(Screen parent) {
        super(Component.translatable("gui.allwidgets"), parent);
    }

    @Override
    protected void init() {
        int x = 20, y = 24;
        add(StyledButton.of(x, y, 140, 20, Component.literal("Button"), () -> showOk(Component.literal("Clicked"))));
        add(StyledButton.of(x + 144, y, 140, 20, Component.literal("Disabled"), () -> {})).active(false);
        y += 24;
        add(new StyledToggle(x, y, 140, 20, Component.literal("Toggle"), true, v -> {}));
        add(new StyledCycle<>(x + 144, y, 140, 20, Component.literal("Cycle"), List.of("A", "B", "C"), "A", Component::literal, v -> {}));
        y += 24;
        add(NumberSlider.ofInt(x, y, 140, 20, Component.literal("Int"), 0, 100, 50, v -> {}));
        add(new NumberSlider(x + 144, y, 140, 20, Component.literal("Decimal"), 0, 1, 0.5, 2, v -> {}));
        y += 24;
        EditBox box = add(new EditBox(font, x, y, 284, 18, Component.literal("Text")));
        box.setValue("&aText field &lwith &6codes");
        y += 22;
        add(new FormatPalette(this, x, y));
        y += 16;
        add(new ColorPicker(x, y, 120, 100, 0x3080FF, c -> {}));
        add(StyledButton.of(width / 2 - 50, height - 24, 100, 20, Component.translatable("gui.main.style"), () -> {
            infinityitemeditor.gui.style.StyleManager.next();
        }));
    }
}
