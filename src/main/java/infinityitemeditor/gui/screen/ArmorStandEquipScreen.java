package infinityitemeditor.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.core.ItemActions;
import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.ItemEditScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import infinityitemeditor.compat.McCompat;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The original's armor stand equipment screen: your inventory and the stand's equipment side by
 * side on the equipment.png background, with both models. Click one of your items to pick up a
 * copy of it, then click a stand slot to put it there (the stand's old item is picked up in turn).
 * Right-click a stand slot to empty it; Escape puts the picked-up item away.
 */
public class ArmorStandEquipScreen extends ItemEditScreen {
    public static final Identifier INVENTORY_LOCATION = Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, "textures/gui/equipment.png");
    public static final Identifier EMPTY_ARMOR_SLOT_SWORD = Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, "textures/item/empty_armor_slot_sword.png");
    private static final int IMAGE_W = 176, IMAGE_H = 166;
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Identifier[] ARMOR_ICONS = {InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
            InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS};

    /** A slot of the screen: either a player inventory index or a stand equipment slot. */
    private record SlotPos(int x, int y, int inventoryIndex, @Nullable EquipmentSlot standSlot, @Nullable Identifier sprite, @Nullable Identifier texture) {
    }

    private final List<SlotPos> slots = new ArrayList<>();
    private ItemStack carried = ItemStack.EMPTY;
    private @Nullable LivingEntity stand;
    private int left, top;

    public ArmorStandEquipScreen(@Nullable Screen parent, EditSession session) {
        super(Component.translatable("gui.armorstandequipment"), parent, session);
        showPreview = false;
        // Player armor, inventory, hotbar and offhand, then the stand's hands and armor (EquipmentContainer).
        for (int k = 0; k < 4; k++) slots.add(new SlotPos(8, 8 + k * 18, 39 - k, null, ARMOR_ICONS[k], null));
        for (int l = 0; l < 3; l++) for (int j = 0; j < 9; j++) slots.add(new SlotPos(8 + j * 18, 84 + l * 18, j + (l + 1) * 9, null, null, null));
        for (int i = 0; i < 9; i++) slots.add(new SlotPos(8 + i * 18, 142, i, null, null, null));
        slots.add(new SlotPos(77, 62, 40, null, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD, null));
        slots.add(new SlotPos(83, 8, -1, EquipmentSlot.MAINHAND, null, EMPTY_ARMOR_SLOT_SWORD));
        slots.add(new SlotPos(83, 26, -1, EquipmentSlot.OFFHAND, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD, null));
        for (int k = 0; k < 4; k++) slots.add(new SlotPos(152, 8 + k * 18, -1, ARMOR[k], ARMOR_ICONS[k], null));
    }

    // ---------------------------------------------------------------- data

    private CompoundTag data() {
        TypedEntityData<EntityType<?>> data = stack().get(DataComponents.ENTITY_DATA);
        return data != null ? data.copyTagWithoutId() : new CompoundTag();
    }

    private ItemStack equipment(EquipmentSlot slot) {
        Tag item = data().getCompoundOrEmpty("equipment").get(slot.getSerializedName());
        return item == null ? ItemStack.EMPTY : ItemData.fromTag(item).result().orElse(ItemStack.EMPTY);
    }

    private void setEquipment(EquipmentSlot slot, ItemStack item) {
        CompoundTag tag = data();
        CompoundTag equipment = tag.getCompoundOrEmpty("equipment");
        if (item.isEmpty()) equipment.remove(slot.getSerializedName());
        else equipment.put(slot.getSerializedName(), ItemData.toTag(item));
        if (equipment.isEmpty()) tag.remove("equipment");
        else tag.put("equipment", equipment);
        apply(ItemData.withEntityData(stack(), ItemData.entityType(stack(), EntityTypes.ARMOR_STAND), tag));
        updateStand();
    }

    private ItemStack itemIn(SlotPos slot) {
        if (slot.standSlot() != null) return equipment(slot.standSlot());
        return minecraft.player != null ? minecraft.player.getInventory().getItem(slot.inventoryIndex()) : ItemStack.EMPTY;
    }

    private void updateStand() {
        if (minecraft.level == null) {
            stand = null;
            return;
        }
        try {
            // The mob the item spawns (an armor stand for armor stand items), wearing its equipment.
            EntityType<?> type = ItemData.entityType(stack(), EntityTypes.ARMOR_STAND);
            net.minecraft.world.entity.Entity created = type.create(minecraft.level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
            LivingEntity s = created instanceof LivingEntity living ? living : new ArmorStand(EntityTypes.ARMOR_STAND, minecraft.level);
            TypedEntityData<EntityType<?>> data = stack().get(DataComponents.ENTITY_DATA);
            if (data != null && data.type() == type) data.loadInto(s);
            // Never added to the level, so it needs an ID for rendering its held items.
            s.setId(-1_000_002);
            s.setInvisible(false);
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                s.setItemSlot(slot, equipment(slot));
            }
            stand = s;
        } catch (RuntimeException e) {
            stand = null;
        }
    }

    /** True when no equipment slot drops on death (drop_chances all 0). */
    private boolean neverDrops() {
        CompoundTag chances = data().getCompoundOrEmpty("drop_chances");
        if (chances.isEmpty()) return false;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (chances.getFloatOr(slot.getSerializedName(), 0.085f) > 0f) return false;
        }
        return true;
    }

    private void setNeverDrops(boolean never) {
        CompoundTag tag = data();
        if (never) {
            CompoundTag chances = new CompoundTag();
            for (EquipmentSlot slot : EquipmentSlot.values()) chances.putFloat(slot.getSerializedName(), 0f);
            tag.put("drop_chances", chances);
        } else {
            tag.remove("drop_chances");
        }
        apply(ItemData.withEntityData(stack(), ItemData.entityType(stack(), EntityTypes.ARMOR_STAND), tag));
    }

    // ---------------------------------------------------------------- screen

    @Override
    protected void init() {
        left = (width - IMAGE_W) / 2;
        top = (height - IMAGE_H) / 2;
        updateStand();
        // Mobs drop their gear (8.5% a slot) when they die; this keeps it on them for good.
        if (ItemData.entityType(stack(), EntityTypes.ARMOR_STAND) != EntityTypes.ARMOR_STAND) {
            add(new infinityitemeditor.gui.widget.StyledToggle(left, top + IMAGE_H + 4, IMAGE_W, 20,
                    Component.translatable("gui.equipment.neverdrop"), neverDrops(), this::setNeverDrops))
                    .tooltip(Component.translatable("gui.equipment.neverdrop.tooltip"));
        }
        addFooter();
    }

    private @Nullable SlotPos slotAt(double mx, double my) {
        for (SlotPos slot : slots) {
            if (GuiUtil.inside(mx, my, left + slot.x() - 1, top + slot.y() - 1, 18, 18)) return slot;
        }
        return null;
    }

    private void extractPanel(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.blit(McCompat.GUI_TEXTURED, INVENTORY_LOCATION, left, top, 0, 0, IMAGE_W, IMAGE_H, 256, 256);
        if (minecraft.player != null) {
            McCompat.entityFollowsMouse(g, left + 26, top + 8, left + 75, top + 78, 30, 0.0625f, mouseX, mouseY, minecraft.player);
        }
        if (stand != null) {
            McCompat.entityFollowsMouse(g, left + 101, top + 8, left + 150, top + 78, 30, 0.0625f, mouseX, mouseY, stand);
        }
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // Drawn here, after the screen background, so the background does not cover it.
        extractPanel(g, mouseX, mouseY);
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        SlotPos hovered = slotAt(mouseX, mouseY);
        for (SlotPos slot : slots) {
            int x = left + slot.x(), y = top + slot.y();
            ItemStack item = itemIn(slot);
            if (item.isEmpty()) {
                if (slot.sprite() != null) g.blitSprite(McCompat.GUI_TEXTURED, slot.sprite(), x, y, 16, 16);
                else if (slot.texture() != null) g.blit(McCompat.GUI_TEXTURED, slot.texture(), x, y, 0, 0, 16, 16, 16, 16);
            } else {
                g.item(item, x, y);
                g.itemDecorations(font, item, x, y);
            }
            if (slot == hovered) g.fill(x, y, x + 16, y + 16, 0x80FFFFFF);
        }
        if (!carried.isEmpty()) {
            g.item(carried, mouseX - 8, mouseY - 8);
            g.itemDecorations(font, carried, mouseX - 8, mouseY - 8);
        } else if (hovered != null && !itemIn(hovered).isEmpty()) {
            g.setTooltipForNextFrame(font, itemIn(hovered), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        SlotPos slot = slotAt(event.x(), event.y());
        if (slot == null) return super.mouseClicked(event, doubleClick);
        ItemStack inSlot = itemIn(slot);
        if (slot.standSlot() != null) {
            if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                setEquipment(slot.standSlot(), ItemStack.EMPTY);
            } else {
                ItemStack put = carried;
                carried = inSlot.copy();
                setEquipment(slot.standSlot(), put.copy());
            }
        } else if (carried.isEmpty()) {
            carried = inSlot.copy();
        } else if (inSlot.isEmpty() && ItemActions.setInventorySlot(slot.inventoryIndex(), carried)) {
            carried = ItemStack.EMPTY;
        } else {
            carried = inSlot.copy();
        }
        return true;
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE && !carried.isEmpty()) {
            carried = ItemStack.EMPTY;
            return true;
        }
        return super.keyPressed(event);
    }
}
