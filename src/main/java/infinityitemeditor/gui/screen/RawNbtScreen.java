package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.StyledButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The whole item as SNBT text: {id:"...", count:1, components:{...}}. */
public class RawNbtScreen extends ItemEditScreen {
    private MultiLineEditBox editor;
    private String text;

    public RawNbtScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.rawnbt"), parent, session);
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        if (text == null) text = ItemData.toPrettySnbt(ItemData.toTag(stack()));
        int top = 58;
        editor = add(MultiLineEditBox.builder().setX(10).setY(top).build(font, width - 20, height - top - 56, title));
        editor.setCharacterLimit(Integer.MAX_VALUE);
        editor.setValue(text);
        editor.setValueListener(v -> {
            text = v;
            check();
        });
        check();
        // Live: every valid edit applies while typing (the 1.16 raw editor's live mode).
        add(new infinityitemeditor.gui.widget.StyledToggle(width - 130, 26, 120, 20, Component.translatable("gui.rawnbt.live"), live, v -> {
            live = v;
            check();
        }));
        int by = height - 50;
        int bw = (width - 20 - 12) / 4;
        add(StyledButton.of(10, by, bw, 20, Component.translatable("gui.rawnbt.apply"), () -> {
            if (apply(ItemData.fromSnbt(text))) showOk(Component.translatable("gui.component.applied"));
        }));
        add(StyledButton.of(10 + bw + 4, by, bw, 20, Component.translatable("gui.component.format"), () -> {
            var parsed = ItemData.parseSnbt(text);
            if (parsed.result().isPresent()) {
                text = ItemData.toPrettySnbt(parsed.result().get());
                editor.setValue(text);
            } else {
                showError(parsed.error().map(e -> e.message()).orElse("Invalid SNBT"));
            }
        }));
        add(StyledButton.of(10 + (bw + 4) * 2, by, bw, 20, Component.translatable("gui.component.reload"), () -> {
            text = ItemData.toPrettySnbt(ItemData.toTag(stack()));
            editor.setValue(text);
        }));
        add(StyledButton.of(10 + (bw + 4) * 3, by, bw, 20, Component.translatable("gui.loreeditor.copy"), () -> {
            minecraft.keyboardHandler.setClipboard(text);
            showOk(Component.translatable("gui.main.copied"));
        }));
        addFooter();
        setInitialFocus(editor);
    }

    private static boolean live;
    /** Why the text is not a valid item, or null when it is. */
    private String problem;

    /** Checks the text; in live mode a valid item is applied at once. */
    private void check() {
        var result = ItemData.fromSnbt(text);
        if (result.result().isPresent()) {
            problem = null;
            if (live && !ItemData.toSnbt(result.result().get()).equals(ItemData.toSnbt(stack()))) {
                setStack(result.result().get());
            }
        } else {
            problem = result.error().map(e -> e.message()).orElse("Invalid SNBT");
        }
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        g.text(font, Component.translatable("gui.rawnbt.help"), 50, 30, StyleManager.get().mutedColor());
        Component status = problem == null ? Component.translatable("gui.rawnbt.valid").withStyle(net.minecraft.ChatFormatting.GREEN)
                : Component.literal(infinityitemeditor.gui.GuiUtil.ellipsize(font, problem, width - 60)).withStyle(net.minecraft.ChatFormatting.RED);
        g.text(font, status, 50, 44, 0xFFFFFFFF);
    }
}
