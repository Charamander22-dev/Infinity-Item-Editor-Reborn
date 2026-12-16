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
        add(StyledButton.of(width / 2 - 100, fieldY + 50, 98, 20, Component.translatable("gui.lock.makekey"), this::makeKey));
        add(StyledButton.of(width / 2 + 2, fieldY + 50, 98, 20, Component.translatable("gui.lock.newpair"), this::newPair));
        add(StyledButton.of(width / 2 - 100, fieldY + 74, 200, 20, Component.translatable("gui.lock.offhand"), this::lockToOffhand));
        addFooter();
    }

    /** Locks this container to a new key named like the lock field, and gives the key. */
    private void newPair() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;
        if (!infinityitemeditor.core.LockKeys.canLock(stack())) {
            mc.player.sendOverlayMessage(Component.translatable("gui.lock.notcontainer"));
            return;
        }
        net.minecraft.world.item.ItemStack key = infinityitemeditor.core.LockKeys.newKey(lockField.getValue());
        if (!setComponent(DataComponents.LOCK, infinityitemeditor.core.LockKeys.lockMatching(key))) return;
        if (infinityitemeditor.core.ItemActions.give(key.copy())) {
            mc.player.sendOverlayMessage(Component.translatable("gui.lock.keygiven", key.getHoverName()));
        }
    }

    /** Locks this container so only the item in the offhand (exactly as it is) opens it. */
    private void lockToOffhand() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;
        net.minecraft.world.item.ItemStack key = mc.player.getOffhandItem();
        if (key.isEmpty()) {
            mc.player.sendOverlayMessage(Component.translatable("gui.lock.nooffhand"));
            return;
        }
        if (!infinityitemeditor.core.LockKeys.canLock(stack())) {
            mc.player.sendOverlayMessage(Component.translatable("gui.lock.notcontainer"));
            return;
        }
        if (setComponent(DataComponents.LOCK, infinityitemeditor.core.LockKeys.lockMatching(key))) {
            mc.player.sendOverlayMessage(Component.translatable("gui.lock.locked", key.getHoverName()));
        }
    }

    /** Gives the player an item that opens this lock. */
    private void makeKey() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;
        infinityitemeditor.core.LockKeys.Key key = infinityitemeditor.core.LockKeys.keyFor(stack());
        if (key == null) {
            mc.player.sendOverlayMessage(Component.translatable("gui.lock.nolock"));
            return;
        }
        if (infinityitemeditor.core.ItemActions.give(key.stack().copy())) {
            mc.player.sendOverlayMessage(Component.translatable(key.partialIgnored() ? "gui.lock.keygiven.partial" : "gui.lock.keygiven",
                    key.stack().getHoverName()));
        }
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
        g.centeredText(font, Component.translatable("gui.genericblock.help"), width / 2, height / 2 + 100, StyleManager.get().mutedColor());
    }
}
