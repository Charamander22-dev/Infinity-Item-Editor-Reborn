package infinityitemeditor.gui;

import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.config.Config;
import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.style.StyleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.equipment.Equippable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The 3D dummy beside every item editor: an armor stand wearing (or holding) the edited item, or
 * the mob itself for spawn eggs and armor stands. It spins on its own; drag the model to turn it,
 * drag the title bar to move the panel, and click "–" to fold it away.
 */
public final class DummyPreview {
    private static final int W = 78, H = 118, TITLE = 12;

    private @Nullable ItemStack builtFor;
    private @Nullable LivingEntity entity;
    private float yaw = 200f, pitch = -8f;
    private long lastDrag, lastFrame;
    private boolean movingPanel, turningModel;
    private double grabX, grabY;

    private static int width(boolean collapsed) {
        return collapsed ? 46 : W;
    }

    private static int height(boolean collapsed) {
        return collapsed ? TITLE : H;
    }

    private int x(int screenW) {
        Config c = Config.get();
        int w = width(c.dummyCollapsed);
        int x = c.dummyX < 0 ? screenW - w - 6 : c.dummyX;
        return Math.max(0, Math.min(screenW - w, x));
    }

    private int y(int screenH) {
        Config c = Config.get();
        int h = height(c.dummyCollapsed);
        int y = c.dummyY < 0 ? 22 : c.dummyY;
        return Math.max(0, Math.min(screenH - h, y));
    }

    public void draw(GuiGraphicsExtractor g, Font font, int screenW, int screenH, ItemStack stack, int mouseX, int mouseY) {
        Config c = Config.get();
        boolean collapsed = c.dummyCollapsed;
        int x = x(screenW), y = y(screenH), w = width(collapsed), h = height(collapsed);
        var style = StyleManager.get();
        style.panel(g, x, y, w, h);
        g.fill(x + 1, y + 1, x + w - 1, y + TITLE, 0x60000000);
        g.text(font, Component.translatable("gui.dummy.title"), x + 4, y + 2, 0xFFFFFFFF);
        boolean overToggle = GuiUtil.inside(mouseX, mouseY, x + w - 11, y, 11, TITLE);
        g.text(font, collapsed ? "+" : "–", x + w - 9, y + 2, overToggle ? 0xFFFFFF55 : 0xFFA0A0A0);
        if (collapsed) return;

        long now = net.minecraft.util.Util.getMillis();
        if (lastFrame != 0 && !turningModel && now - lastDrag > 2500) yaw += (now - lastFrame) * 0.05f;
        lastFrame = now;

        LivingEntity e = entityFor(stack);
        int bx0 = x + 2, by0 = y + TITLE + 1, bx1 = x + w - 2, by1 = y + h - 2;
        if (e == null) {
            g.centeredText(font, Component.literal("?"), (bx0 + bx1) / 2, (by0 + by1) / 2 - 4, style.mutedColor());
            return;
        }
        try {
            drawEntity(g, e, bx0, by0, bx1, by1);
        } catch (RuntimeException ex) {
            InfinityItemEditor.LOGGER.debug("Dummy preview failed", ex);
            entity = null;
        }
        if (GuiUtil.inside(mouseX, mouseY, bx0, by0, bx1 - bx0, by1 - by0) && !turningModel) {
            g.setTooltipForNextFrame(font, Component.translatable("gui.dummy.tooltip"), mouseX, mouseY);
        }
    }

    private void drawEntity(GuiGraphicsExtractor g, LivingEntity e, int x0, int y0, int x1, int y1) {
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        EntityRenderer<? super LivingEntity, ?> renderer = dispatcher.getRenderer(e);
        EntityRenderState state = renderer.createRenderState(e, 1.0F);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = yaw;
            living.yRot = 0;
            living.xRot = 0;
            if (living.pose == Pose.FALL_FLYING) living.pose = Pose.STANDING;
            living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
            living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
            living.scale = 1.0F;
        }
        float bbH = Math.max(0.3f, state.boundingBoxHeight), bbW = Math.max(0.3f, state.boundingBoxWidth);
        int size = (int) Math.max(4, Math.min((y1 - y0 - 10) / bbH, (x1 - x0 - 6) / (bbW * 1.5f)));
        Quaternionf tilt = new Quaternionf().rotateX(pitch * (float) (Math.PI / 180.0));
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(tilt);
        Vector3f translation = new Vector3f(0.0F, bbH / 2.0F + 0.0625F, 0.0F);
        g.entity(state, size, translation, rotation, tilt, x0, y0, x1, y1);
    }

    /** The dummy for the stack, rebuilt only when the stack changes. */
    private @Nullable LivingEntity entityFor(ItemStack stack) {
        if (builtFor != null && ItemStack.matches(builtFor, stack) && entity != null) return entity;
        builtFor = stack.copy();
        entity = build(stack);
        return entity;
    }

    private static @Nullable LivingEntity build(ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        try {
            // Spawn eggs and armor stands: the mob itself, with the item's entity data.
            boolean placesMob = stack.getItem() instanceof SpawnEggItem || stack.is(net.minecraft.world.item.Items.ARMOR_STAND);
            if (placesMob) {
                EntityType<?> type = ItemData.entityType(stack, EntityTypes.ARMOR_STAND);
                Entity created = type.create(mc.level, EntitySpawnReason.LOAD);
                if (created instanceof LivingEntity living) {
                    TypedEntityData<EntityType<?>> data = stack.get(DataComponents.ENTITY_DATA);
                    if (data != null) {
                        try {
                            data.loadInto(living);
                        } catch (RuntimeException ignored) {
                            // Show the plain mob.
                        }
                    }
                    living.setId(-1_000_101);
                    living.setInvisible(false);
                    if (living instanceof ArmorStand stand && !data(stack).contains("ShowArms")) stand.setShowArms(true);
                    return living;
                }
            }
            ArmorStand stand = new ArmorStand(EntityTypes.ARMOR_STAND, mc.level);
            // A preview entity is never added to the level, so it has no ID; rendering held items asks for one.
            stand.setId(-1_000_102);
            stand.setShowArms(true);
            stand.setNoBasePlate(false);
            if (!stack.isEmpty()) stand.setItemSlot(slotFor(stack), stack.copy());
            return stand;
        } catch (RuntimeException e) {
            InfinityItemEditor.LOGGER.debug("Dummy preview entity failed", e);
            return null;
        }
    }

    private static net.minecraft.nbt.CompoundTag data(ItemStack stack) {
        return ItemData.entityTag(stack);
    }

    /** Armor and heads on the body, everything else in the hand. */
    private static EquipmentSlot slotFor(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable != null) {
            EquipmentSlot slot = equippable.slot();
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR || slot == EquipmentSlot.OFFHAND) return slot;
        }
        return EquipmentSlot.MAINHAND;
    }

    // ---------------------------------------------------------------- input

    /** True when the click was on the panel (the screen should not use it). */
    public boolean mouseClicked(double mx, double my, int screenW, int screenH) {
        Config c = Config.get();
        int x = x(screenW), y = y(screenH), w = width(c.dummyCollapsed), h = height(c.dummyCollapsed);
        if (!GuiUtil.inside(mx, my, x, y, w, h)) return false;
        if (GuiUtil.inside(mx, my, x + w - 11, y, 11, TITLE)) {
            c.dummyCollapsed = !c.dummyCollapsed;
            c.save();
            return true;
        }
        if (my < y + TITLE) {
            movingPanel = true;
            grabX = mx - x;
            grabY = my - y;
        } else {
            turningModel = true;
        }
        return true;
    }

    public boolean mouseDragged(double mx, double my, double dx, double dy, int screenW, int screenH) {
        if (movingPanel) {
            Config c = Config.get();
            c.dummyX = (int) Math.max(0, Math.min(screenW - width(c.dummyCollapsed), mx - grabX));
            c.dummyY = (int) Math.max(0, Math.min(screenH - height(c.dummyCollapsed), my - grabY));
            return true;
        }
        if (turningModel) {
            yaw -= (float) dx * 2.5f;
            pitch = Math.max(-40f, Math.min(40f, pitch - (float) dy * 1.5f));
            lastDrag = net.minecraft.util.Util.getMillis();
            return true;
        }
        return false;
    }

    public boolean mouseReleased() {
        boolean was = movingPanel || turningModel;
        if (movingPanel) Config.save();
        movingPanel = false;
        turningModel = false;
        return was;
    }
}
