package infinityitemeditor.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.compat.McCompat;
import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.GlowPalette;
import infinityitemeditor.gui.widget.NumberSlider;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.gui.widget.StyledToggle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Rotations;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import org.jspecify.annotations.Nullable;

/**
 * Pose, properties and equipment of the armor stand an item places. Writes the entity_data
 * component, so it works on armor stands and on any other item that should carry the data.
 */
public class ArmorStandScreen extends ItemEditScreen {
    private static final String[] PARTS = {"Head", "Body", "LeftArm", "RightArm", "LeftLeg", "RightLeg"};
    private static final String[] PART_KEYS = {"head", "body", "leftarm", "rightarm", "leftleg", "rightleg"};
    private static final Rotations[] DEFAULTS = {ArmorStand.DEFAULT_HEAD_POSE, ArmorStand.DEFAULT_BODY_POSE, ArmorStand.DEFAULT_LEFT_ARM_POSE,
            ArmorStand.DEFAULT_RIGHT_ARM_POSE, ArmorStand.DEFAULT_LEFT_LEG_POSE, ArmorStand.DEFAULT_RIGHT_LEG_POSE};
    private static final String[] FLAGS = {"Invisible", "Marker", "NoBasePlate", "NoGravity", "ShowArms", "Small", "Invulnerable", "Glowing", "Silent", "CustomNameVisible"};
    /** Equipment slot names as saved in the "equipment" compound, in display order. */
    private static final String[] SLOTS = {"head", "chest", "legs", "feet", "mainhand", "offhand"};

    /** DisabledSlots: one bit per slot, at offset 0 (take), 8 (replace) and 16 (put). */
    private static final int[] DISABLED_OFFSETS = {0, 8, 16};
    private static final String[] DISABLED_KEYS = {"take", "replace", "put"};
    private static final int CELL = 10;

    private int part;
    private @Nullable ArmorStand preview;
    private int slotsX, slotsY;
    private int disabledX, disabledY;
    /** Rotation of the preview by dragging, in pixels of mouse movement; 0 follows the mouse. */
    private double dragYaw;
    private boolean draggingPreview;

    private int disabledSlots() {
        return data().getIntOr("DisabledSlots", 0);
    }

    private static net.minecraft.world.entity.EquipmentSlot equipmentSlot(int column) {
        return net.minecraft.world.entity.EquipmentSlot.byName(SLOTS[column]);
    }

    private void toggleDisabled(int column, int row) {
        int bit = equipmentSlot(column).getFilterBit(DISABLED_OFFSETS[row]);
        CompoundTag tag = data();
        int value = tag.getIntOr("DisabledSlots", 0) ^ bit;
        if (value == 0) tag.remove("DisabledSlots");
        else tag.putInt("DisabledSlots", value);
        writeData(tag);
    }

    public ArmorStandScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.armorstandeditor"), parent, session);
        showDummy = false; // it has its own, larger posed preview
    }

    // ---------------------------------------------------------------- data

    private CompoundTag data() {
        TypedEntityData<EntityType<?>> data = stack().get(DataComponents.ENTITY_DATA);
        return data != null ? data.copyTagWithoutId() : new CompoundTag();
    }

    private void writeData(CompoundTag tag) {
        apply(ItemData.withEntityData(stack(), ItemData.entityType(stack(), EntityTypes.ARMOR_STAND), tag));
        updatePreview();
    }

    private Rotations pose(CompoundTag tag, int index) {
        CompoundTag poseTag = tag.getCompoundOrEmpty("Pose");
        if (poseTag.get(PARTS[index]) instanceof ListTag list && list.size() == 3) {
            return new Rotations(list.getFloatOr(0, 0), list.getFloatOr(1, 0), list.getFloatOr(2, 0));
        }
        return DEFAULTS[index];
    }

    private void setPose(int index, Rotations rotations) {
        CompoundTag tag = data();
        CompoundTag poseTag = tag.getCompoundOrEmpty("Pose");
        ListTag list = new ListTag();
        list.add(FloatTag.valueOf(rotations.x()));
        list.add(FloatTag.valueOf(rotations.y()));
        list.add(FloatTag.valueOf(rotations.z()));
        poseTag.put(PARTS[index], list);
        tag.put("Pose", poseTag);
        writeData(tag);
    }

    private ItemStack equipment(String slot) {
        Tag item = data().getCompoundOrEmpty("equipment").get(slot);
        if (item == null) return ItemStack.EMPTY;
        return ItemData.fromTag(item).result().orElse(ItemStack.EMPTY);
    }

    private void setEquipment(String slot, ItemStack stack) {
        CompoundTag tag = data();
        CompoundTag equipment = tag.getCompoundOrEmpty("equipment");
        if (stack.isEmpty()) {
            equipment.remove(slot);
        } else {
            equipment.put(slot, ItemData.toTag(stack));
        }
        if (equipment.isEmpty()) tag.remove("equipment");
        else tag.put("equipment", equipment);
        writeData(tag);
    }

    // ---------------------------------------------------------------- widgets

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        int x = 10, y = 50;
        // As in 1.16, the arm parts are only offered while the stand shows its arms.
        boolean arms = data().getBooleanOr("ShowArms", false);
        if (!arms && (part == 2 || part == 3)) part = 0;
        for (int i = 0; i < PARTS.length; i++) {
            int index = i;
            if (!arms && (i == 2 || i == 3)) continue;
            add(StyledButton.of(x, y + i * 20, 90, 18, Component.translatable("gui.armorstandeditor." + PART_KEYS[i]), () -> {
                part = index;
                rebuildWidgets();
            }).selected(part == i));
        }
        Rotations r = pose(data(), part);
        int sx = 106;
        int sw = Math.min(160, width - sx - 200);
        NumberSlider px = add(new NumberSlider(sx, y, sw, 18, Component.literal("X"), -180, 180, wrap(r.x()), 1, v -> {}));
        NumberSlider py = add(new NumberSlider(sx, y + 20, sw, 18, Component.literal("Y"), -180, 180, wrap(r.y()), 1, v -> {}));
        NumberSlider pz = add(new NumberSlider(sx, y + 40, sw, 18, Component.literal("Z"), -180, 180, wrap(r.z()), 1, v -> {}));
        // One callback for all three, so each write has the latest values of the others.
        Runnable write = () -> setPose(part, new Rotations((float) px.getNumber(), (float) py.getNumber(), (float) pz.getNumber()));
        replaceAction(px, write);
        replaceAction(py, write);
        replaceAction(pz, write);
        int resetW = (sw - 4) / 2;
        add(StyledButton.of(sx + resetW + 4, y + 60, sw - resetW - 4, 18, Component.translatable("gui.armorstandeditor.resetall"), () -> {
            CompoundTag tag = data();
            tag.remove("Pose");
            writeData(tag);
            rebuildWidgets();
        })).tooltip(Component.translatable("gui.armorstandeditor.resetall.tooltip"));
        disabledX = sx;
        disabledY = y + 82;
        add(StyledButton.of(sx, y + 60, resetW, 18, Component.translatable("gui.main.reset"), () -> {
            CompoundTag tag = data();
            CompoundTag poseTag = tag.getCompoundOrEmpty("Pose");
            poseTag.remove(PARTS[part]);
            if (poseTag.isEmpty()) tag.remove("Pose");
            else tag.put("Pose", poseTag);
            writeData(tag);
            rebuildWidgets();
        })).tooltip(Component.translatable("gui.armorstandeditor.reset"));

        int ty = y + 6 * 20 + 6;
        int tw = (sw + 96) / 2;
        CompoundTag tag = data();
        for (int i = 0; i < FLAGS.length; i++) {
            String flag = FLAGS[i];
            int col = i % 2, row = i / 2;
            if (ty + row * 15 + 14 > height - 50) break;
            add(new StyledToggle(x + col * (tw + 4), ty + row * 15, tw, 14, Component.translatable("gui.armorstandeditorproperties." + flag.toLowerCase()),
                    tag.getBooleanOr(flag, false), v -> {
                CompoundTag t = data();
                if (v) t.putBoolean(flag, true);
                else t.remove(flag);
                writeData(t);
                if (flag.equals("ShowArms")) rebuildWidgets();
            }));
        }

        int glowY = Math.min(height - 36, ty + ((FLAGS.length + 1) / 2) * 15 + 12);
        add(GlowPalette.forTag(x, glowY, this::data, t -> {
            writeData(t);
            rebuildWidgets();
        }));

        slotsX = width - 30;
        slotsY = 50;
        add(StyledButton.of(width - 34, slotsY + 6 * 22 + 4, 30, 18, Component.literal("..."), () -> open(new ArmorStandEquipScreen(this, session))))
                .tooltip(Component.translatable("gui.armorstandequipment"));
        addFooter();
        updatePreview();
    }

    private static double wrap(float degrees) {
        float d = degrees % 360f;
        if (d > 180) d -= 360;
        if (d < -180) d += 360;
        return d;
    }

    private void replaceAction(NumberSlider slider, Runnable action) {
        slider.setOnChange(v -> action.run());
    }

    private void updatePreview() {
        if (minecraft.level == null) {
            preview = null;
            return;
        }
        try {
            ArmorStand stand = new ArmorStand(EntityTypes.ARMOR_STAND, minecraft.level);
            TypedEntityData<EntityType<?>> data = stack().get(DataComponents.ENTITY_DATA);
            if (data != null) data.loadInto(stand);
            // A preview entity is never added to the level, so it has no ID; rendering its held
            // items asks for one. Negative IDs are never used by the game's own entities.
            stand.setId(-1_000_001);
            CompoundTag tag = data();
            for (int i = 0; i < PARTS.length; i++) {
                Rotations r = pose(tag, i);
                switch (i) {
                    case 0 -> stand.setHeadPose(r);
                    case 1 -> stand.setBodyPose(r);
                    case 2 -> stand.setLeftArmPose(r);
                    case 3 -> stand.setRightArmPose(r);
                    case 4 -> stand.setLeftLegPose(r);
                    default -> stand.setRightLegPose(r);
                }
            }
            stand.setShowArms(tag.getBooleanOr("ShowArms", false));
            stand.setNoBasePlate(tag.getBooleanOr("NoBasePlate", false));
            stand.setInvisible(false);
            for (String slot : SLOTS) {
                net.minecraft.world.entity.EquipmentSlot eq = net.minecraft.world.entity.EquipmentSlot.byName(slot);
                stand.setItemSlot(eq, equipment(slot));
            }
            preview = stand;
        } catch (RuntimeException e) {
            InfinityItemEditor.LOGGER.debug("Armor stand preview failed", e);
            preview = null;
        }
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        int boxX1 = width - 190, boxX2 = width - 40, boxY1 = 40, boxY2 = height - 40;
        StyleManager.get().panel(g, boxX1, boxY1, boxX2 - boxX1, boxY2 - boxY1);
        if (preview != null) {
            int size = Math.max(20, (boxY2 - boxY1) / 3);
            // Dragged: face where the drag left it; otherwise follow the mouse.
            boolean dragged = draggingPreview || dragYaw != 0;
            int lookX = dragged ? (int) ((boxX1 + boxX2) / 2 + dragYaw) : mouseX;
            int lookY = dragged ? (boxY1 + boxY2) / 2 - size : mouseY;
            McCompat.entityFollowsMouse(g, boxX1, boxY1, boxX2, boxY2, size, 0.0625f, lookX, lookY, preview);
        }
        // DisabledSlots grid: a row per action, a column per slot.
        int disabled = disabledSlots();
        int muted = StyleManager.get().mutedColor();
        int labelW = 44;
        for (int row = 0; row < DISABLED_OFFSETS.length; row++) {
            int ry = disabledY + row * (CELL + 2);
            g.text(font, Component.translatable("gui.armorstandeditor.disabled." + DISABLED_KEYS[row]), disabledX, ry + 1, muted);
            for (int col = 0; col < SLOTS.length; col++) {
                int cx = disabledX + labelW + col * (CELL + 2);
                boolean on = (disabled & equipmentSlot(col).getFilterBit(DISABLED_OFFSETS[row])) != 0;
                boolean hovered = GuiUtil.inside(mouseX, mouseY, cx, ry, CELL, CELL);
                g.fill(cx, ry, cx + CELL, ry + CELL, hovered ? 0xFF808080 : 0xFF404040);
                g.fill(cx + 1, ry + 1, cx + CELL - 1, ry + CELL - 1, on ? 0xFFFF5555 : 0xFF202020);
                if (hovered) {
                    g.setComponentTooltipForNextFrame(font, java.util.List.of(
                            Component.translatable("gui.armorstandeditor.disabled"),
                            Component.literal(SLOTS[col] + ": ").withStyle(net.minecraft.ChatFormatting.YELLOW)
                                    .append(Component.translatable("gui.armorstandeditor.disabled." + DISABLED_KEYS[row]))
                                    .append(Component.literal(" " + (on ? "✔" : "✘")))), mouseX, mouseY);
                }
            }
        }
        g.text(font, Component.translatable("gui.armorstandeditor.equipment"), slotsX - 40, slotsY - 10, StyleManager.get().mutedColor());
        for (int i = 0; i < SLOTS.length; i++) {
            int sy = slotsY + i * 22;
            boolean hovered = GuiUtil.inside(mouseX, mouseY, slotsX, sy, 20, 20);
            StyleManager.get().slot(g, slotsX, sy, 20, hovered);
            ItemStack item = equipment(SLOTS[i]);
            if (!item.isEmpty()) {
                g.item(item, slotsX + 2, sy + 2);
                g.itemDecorations(font, item, slotsX + 2, sy + 2);
            }
            if (hovered) {
                java.util.List<Component> tip = new java.util.ArrayList<>();
                tip.add(Component.literal(SLOTS[i]).withStyle(net.minecraft.ChatFormatting.YELLOW));
                if (!item.isEmpty()) tip.add(item.getHoverName());
                tip.add(Component.translatable("gui.armorstandeditor.slothelp").withStyle(net.minecraft.ChatFormatting.GRAY));
                g.setComponentTooltipForNextFrame(font, tip, mouseX, mouseY);
            }
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingPreview) {
            dragYaw += dx;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingPreview = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (slotClicked(event)) return true;
        for (int row = 0; row < DISABLED_OFFSETS.length; row++) {
            for (int col = 0; col < SLOTS.length; col++) {
                int cx = disabledX + 44 + col * (CELL + 2);
                int ry = disabledY + row * (CELL + 2);
                if (GuiUtil.inside(event.x(), event.y(), cx, ry, CELL, CELL)) {
                    toggleDisabled(col, row);
                    return true;
                }
            }
        }
        if (super.mouseClicked(event, doubleClick)) return true;
        // Drag inside the preview to turn it; right-click there to follow the mouse again.
        if (GuiUtil.inside(event.x(), event.y(), width - 190, 40, 150, height - 80)) {
            if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                dragYaw = 0;
            } else {
                draggingPreview = true;
            }
            return true;
        }
        return false;
    }

    private boolean slotClicked(MouseButtonEvent event) {
        for (int i = 0; i < SLOTS.length; i++) {
            int sy = slotsY + i * 22;
            if (GuiUtil.inside(event.x(), event.y(), slotsX, sy, 20, 20)) {
                String slot = SLOTS[i];
                if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                    setEquipment(slot, ItemStack.EMPTY);
                } else if (event.hasShiftDown()) {
                    ItemStack held = minecraft.player != null ? minecraft.player.getMainHandItem() : ItemStack.EMPTY;
                    setEquipment(slot, held.copy());
                } else {
                    ItemStack current = equipment(slot);
                    open(new MainScreen(this, EditSession.nested(current, edited -> setEquipment(slot, edited))));
                }
                return true;
            }
        }
        return false;
    }
}
