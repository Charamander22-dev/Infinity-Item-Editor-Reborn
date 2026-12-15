package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ItemData;
import infinityitemeditor.core.TextFormat;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.FormatPalette;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.gui.widget.StyledToggle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Edits a text component of the item (custom_name or item_name) with & codes, with a live
 * preview, an option to turn off the default italics, and a link to the full JSON/SNBT form.
 */
public class TextEditorScreen extends ItemEditScreen {
    private final DataComponentType<Component> type;
    private String text;
    private boolean noItalic;

    public TextEditorScreen(Screen parent, EditSession session, DataComponentType<Component> type) {
        super(Component.translatable("gui.texteditor"), parent, session);
        this.type = type;
        Component current = stack().get(type);
        this.text = current != null ? TextFormat.toLegacy(current) : "";
        // An explicit italic:false on the outer component is what this toggle writes.
        this.noItalic = current != null && current.getStyle().equals(current.getStyle().withItalic(false))
                && !current.getStyle().equals(current.getStyle().withItalic(null));
    }

    private Component build() {
        MutableComponent c = TextFormat.parse(text);
        if (noItalic) c = Component.empty().withStyle(s -> s.withItalic(false)).append(c);
        return c;
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        add(new FormatPalette(this, 50, 34));
        EditBox box = add(new EditBox(font, 10, 64, width - 20, 18, title));
        box.setMaxLength(4096);
        box.setValue(text);
        box.setResponder(v -> {
            text = v;
            write();
        });
        add(new StyledToggle(10, 88, 150, 20, Component.translatable("gui.texteditor.noitalic"), noItalic, v -> {
            noItalic = v;
            write();
        }));
        add(StyledButton.of(164, 88, 150, 20, Component.translatable("gui.texteditor.json"), () -> open(new ComponentFormScreen(this, session, type))));
        add(StyledButton.of(318, 88, 100, 20, Component.translatable("gui.component.remove"), () -> {
            text = "";
            setComponent(type, null);
            rebuildWidgets();
        }));
        addFooter();
        setInitialFocus(box);
    }

    private void write() {
        if (text.isEmpty()) {
            setComponent(type, null);
        } else {
            setComponent(type, build());
        }
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        g.text(font, Component.literal(ItemData.componentId(type).toString()), 50, 22, StyleManager.get().mutedColor());
        g.text(font, Component.translatable("gui.texteditor.preview"), 10, 116, StyleManager.get().mutedColor());
        StyleManager.get().panel(g, 10, 128, width - 20, 20);
        g.text(font, stack().getHoverName(), 14, 134, 0xFFFFFFFF);
    }
}
