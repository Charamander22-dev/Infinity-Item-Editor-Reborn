package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.StyledButton;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Edits one data component of the item as SNBT. Any registered component can be added to
 * any item; the value is checked with the component's own codec before it is applied.
 */
public class ComponentEditScreen extends ItemEditScreen {
    private final DataComponentType<?> type;
    private MultiLineEditBox editor;
    private String text;

    /** The raw text editor; only the form's "Raw SNBT" button opens it ({@code fromForm}). */
    public ComponentEditScreen(Screen parent, EditSession session, DataComponentType<?> type, boolean fromForm) {
        super(Component.literal(ItemData.componentId(type).toString()), parent, session);
        this.type = type;
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        int top = 58;
        int w = width - 20;
        int h = height - top - 56;
        if (text == null) {
            text = componentSnbt(type);
        }
        editor = add(MultiLineEditBox.builder()
                .setX(10).setY(top)
                .setPlaceholder(Component.translatable("gui.component.placeholder").withStyle(ChatFormatting.DARK_GRAY))
                .build(font, w, h, title));
        editor.setCharacterLimit(Integer.MAX_VALUE);
        editor.setValue(text);
        editor.setValueListener(v -> text = v);

        int by = height - 50;
        int bw = (w - 16) / 5;
        add(StyledButton.of(10, by, bw, 20, Component.translatable("gui.rawnbt.apply"), this::applyText));
        add(StyledButton.of(10 + (bw + 4), by, bw, 20, Component.translatable("gui.component.format"), this::format));
        add(StyledButton.of(10 + (bw + 4) * 2, by, bw, 20, Component.translatable("gui.component.remove"), () -> {
            if (setComponent(type, null)) {
                text = componentSnbt(type);
                editor.setValue(text);
                showOk(Component.translatable("gui.component.removed"));
            }
        })).tooltip(Component.translatable("gui.component.remove.tooltip"));
        add(StyledButton.of(10 + (bw + 4) * 3, by, bw, 20, Component.translatable("gui.component.default"), () -> {
            setStack(ItemData.resetComponent(stack(), type));
            text = componentSnbt(type);
            editor.setValue(text);
            showOk(Component.translatable("gui.component.reset"));
        })).tooltip(Component.translatable("gui.component.default.tooltip"));
        add(StyledButton.of(10 + (bw + 4) * 4, by, bw, 20, Component.translatable("gui.component.reload"), () -> {
            text = componentSnbt(type);
            editor.setValue(text);
        }));
        addFooter();
        setInitialFocus(editor);
    }

    private void applyText() {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty()) {
            if (setComponent(type, null)) showOk(Component.translatable("gui.component.removed"));
            return;
        }
        if (apply(ItemData.withComponentSnbt(stack(), type, value))) {
            showOk(Component.translatable("gui.component.applied"));
        }
    }

    private void format() {
        var parsed = ItemData.parseSnbt(text == null ? "" : text);
        if (parsed.result().isPresent()) {
            text = ItemData.toPrettySnbt(parsed.result().get());
            editor.setValue(text);
        } else {
            showError(parsed.error().map(e -> e.message()).orElse("Invalid SNBT"));
        }
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        ItemStack s = stack();
        Component state;
        if (ItemData.isOverridden(s, type)) {
            state = s.has(type)
                    ? Component.translatable("gui.component.state.changed").withStyle(ChatFormatting.YELLOW)
                    : Component.translatable("gui.component.state.removed").withStyle(ChatFormatting.RED);
        } else {
            state = s.has(type)
                    ? Component.translatable("gui.component.state.default").withStyle(ChatFormatting.GRAY)
                    : Component.translatable("gui.component.state.absent").withStyle(ChatFormatting.DARK_GRAY);
        }
        g.text(font, state, 50, 26, 0xFFFFFFFF);
        g.text(font, Component.translatable("gui.component.help"), 50, 38, StyleManager.get().mutedColor());
    }
}
