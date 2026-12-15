package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.StyledButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The original's BlockEntityTag screen: the container lock. In 1.16 a lock was the name a key item
 * needed; now it is the minecraft:lock item predicate. This field writes a predicate that matches
 * an item with that custom name, which is what the old lock meant. Advanced opens the raw
 * block entity data.
 */
public class GenericBlockScreen extends ItemEditScreen {
    private EditBox lockField;

    public GenericBlockScreen(@Nullable Screen parent, EditSession session) {
        super(Component.translatable("gui.genericblock"), parent, session);
    }

    @Override
    protected void init() {
        previewX = width / 2 - 16;
        previewY = 24;
        int fieldW = width / 3, fieldH = 20, fieldY = (height - fieldH) / 2;
        lockField = add(new EditBox(font, (width - fieldW) / 2, fieldY, fieldW, fieldH, Component.translatable("block.tag.lock")));
        lockField.setMaxLength(9999);
        lockField.setValue(currentLockName());
        lockField.setResponder(this::setLock);
        add(StyledButton.of(width / 2 - 100, fieldY + 26, 98, 20, Component.translatable("gui.lock"), () -> open(new ComponentFormScreen(this, session, DataComponents.LOCK))));
        add(StyledButton.of(width / 2 + 2, fieldY + 26, 98, 20, Component.translatable("gui.genericblock.data"), () -> open(new ComponentFormScreen(this, session, DataComponents.BLOCK_ENTITY_DATA))));
        addFooter();
    }

    /** The name in a lock written by this screen, or "" for none or a lock of another kind. */
    private String currentLockName() {
        String snbt = componentSnbt(DataComponents.LOCK);
        if (snbt.isEmpty()) return "";
        return ItemData.parseSnbt(snbt).result()
                .flatMap(t -> t.asCompound())
                .flatMap(c -> c.getCompound("components"))
                .flatMap(c -> c.getString("minecraft:custom_name"))
                .orElse("");
    }

    private void setLock(String name) {
        if (name.isEmpty()) {
            setComponent(DataComponents.LOCK, null);
            return;
        }
        String escaped = name.replace("\\", "\\\\").replace("\"", "\\\"");
        apply(ItemData.withComponentSnbt(stack(), DataComponents.LOCK, "{components:{\"minecraft:custom_name\":\"" + escaped + "\"}}"));
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        g.centeredText(font, Component.translatable("block.tag.lock"), width / 2, height / 2 - 30, StyleManager.get().accentColor());
        g.centeredText(font, Component.translatable("gui.genericblock.help"), width / 2, height / 2 + 52, StyleManager.get().mutedColor());
    }
}
