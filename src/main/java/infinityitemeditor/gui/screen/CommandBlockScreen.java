package infinityitemeditor.gui.screen;

import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.gui.widget.StyledToggle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Dedicated editor for Command Blocks and Command Block Minecarts (Command, auto, TrackOutput, CustomName). */
public class CommandBlockScreen extends ItemEditScreen {
    private MultiLineEditBox commandBox;
    private EditBox nameBox;
    private String command;
    private String customName;
    private boolean auto;
    private boolean trackOutput;

    public CommandBlockScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.commandblock"), parent, session);
    }

    private boolean isMinecart() {
        return stack().is(Items.COMMAND_BLOCK_MINECART);
    }

    private void loadFields() {
        CompoundTag tag = readTag();
        command = tag.getStringOr("Command", "");
        customName = tag.getStringOr("CustomName", "");
        auto = tag.getBooleanOr("auto", false);
        trackOutput = tag.getBooleanOr("TrackOutput", true);
    }

    private CompoundTag readTag() {
        if (isMinecart()) {
            var data = stack().get(DataComponents.ENTITY_DATA);
            return data != null ? data.copyTagWithoutId() : new CompoundTag();
        }
        var data = stack().get(DataComponents.BLOCK_ENTITY_DATA);
        return data != null ? data.copyTagWithoutId() : new CompoundTag();
    }

    private void writeTag() {
        CompoundTag tag = readTag();
        tag.putString("Command", command);
        tag.putBoolean("TrackOutput", trackOutput);
        if (!customName.isBlank()) tag.putString("CustomName", customName);
        else tag.remove("CustomName");
        if (isMinecart()) {
            setComponent(DataComponents.ENTITY_DATA, TypedEntityData.of(EntityTypes.COMMAND_BLOCK_MINECART, tag));
        } else {
            tag.putBoolean("auto", auto);
            var beType = net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE
                    .getValue(net.minecraft.resources.Identifier.withDefaultNamespace("command_block"));
            if (beType != null) setComponent(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(beType, tag));
        }
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        if (command == null) loadFields();
        int left = 10;
        int w = width - 20;

        commandBox = add(MultiLineEditBox.builder().setX(left).setY(62).build(font, w, Math.max(60, height - 180), Component.translatable("gui.commandblock.command")));
        commandBox.setCharacterLimit(32500);
        commandBox.setValue(command);
        commandBox.setValueListener(v -> {
            command = v;
            writeTag();
        });

        int y = 62 + Math.max(60, height - 180) + 12;
        nameBox = add(new EditBox(font, left + 90, y, w - 90, 18, Component.translatable("gui.commandblock.customname")));
        nameBox.setMaxLength(256);
        nameBox.setValue(customName);
        nameBox.setResponder(v -> {
            customName = v;
            writeTag();
        });
        y += 26;

        int half = (w - 6) / 2;
        if (!isMinecart()) {
            add(new StyledToggle(left, y, half, 20, Component.translatable("gui.commandblock.auto"), auto, v -> {
                auto = v;
                writeTag();
            }));
        }
        add(new StyledToggle(isMinecart() ? left : left + half + 6, y, isMinecart() ? w : half, 20,
                Component.translatable("gui.commandblock.track"), trackOutput, v -> {
            trackOutput = v;
            writeTag();
        }));
        y += 26;

        add(StyledButton.of(left, y, w, 20, Component.translatable("gui.commandblock.clear"), () -> {
            command = "";
            customName = "";
            commandBox.setValue("");
            nameBox.setValue("");
            writeTag();
        }));
        addFooter();
        setInitialFocus(commandBox);
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        g.text(font, Component.translatable("gui.commandblock.command"), 10, 50, StyleManager.get().mutedColor());
        int nameY = 62 + Math.max(60, height - 180) + 16;
        g.text(font, Component.translatable("gui.commandblock.customname"), 10, nameY, StyleManager.get().mutedColor());
    }
}
