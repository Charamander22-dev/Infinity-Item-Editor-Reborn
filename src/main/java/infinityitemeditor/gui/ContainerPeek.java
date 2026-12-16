package infinityitemeditor.gui;

import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.compat.McCompat;
import infinityitemeditor.config.Config;
import infinityitemeditor.core.InventoryCopy;
import infinityitemeditor.core.ItemData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows the items of the looked-at container (shulker box, chest, barrel, hopper...) under the
 * crosshair, without opening it. The client is not sent container contents, so the items come
 * from the server's block entity query (as F3+I), which needs op.
 */
public final class ContainerPeek {
    private static final int SLOT = 18;
    private static final int COLUMNS = 9;
    private static final long REFRESH_MS = 1000;

    private static BlockPos pos;
    private static List<ItemStack> items;
    private static int size;
    private static long askedAt;
    private static boolean waiting;

    private ContainerPeek() {
    }

    public static void register() {
        McCompat.addHud(Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, "container_peek"), ContainerPeek::draw);
    }

    private static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        BlockPos at = target(mc);
        if (at == null || mc.gui.screen() != null) {
            if (at == null) pos = null;
            return;
        }
        BlockEntity be = mc.level.getBlockEntity(at);
        if (!at.equals(pos)) {
            pos = at.immutable();
            items = null;
            waiting = false;
            askedAt = 0;
            size = be instanceof Container c ? c.getContainerSize() : 27;
        }
        ask(mc);

        int cx = g.guiWidth() / 2;
        int top = g.guiHeight() / 2 + 12;
        Component title = be.getBlockState().getBlock().getName();
        if (items == null) {
            Component line = InventoryCopy.canFetch(mc) ? Component.translatable("gui.peek.loading")
                    : Component.translatable("gui.peek.noop");
            int w = mc.font.width(line) + 8;
            g.fill(cx - w / 2, top, cx + w / 2, top + 12, 0xC0101010);
            g.centeredText(mc.font, line, cx, top + 2, 0xFFA0A0A0);
            return;
        }
        long filled = items.stream().filter(s -> !s.isEmpty()).count();
        Component header = filled == 0 ? Component.translatable("gui.peek.empty", title)
                : Component.translatable("gui.peek.count", title, filled, size);
        int rows = filled == 0 ? 0 : (size + COLUMNS - 1) / COLUMNS;
        int width = Math.max(COLUMNS * SLOT, mc.font.width(header)) + 6;
        int height = 13 + rows * SLOT + 3;
        int x = cx - width / 2;
        g.fill(x, top, x + width, top + height, 0xC0101010);
        g.outline(x, top, width, height, 0xFF5A3C78);
        g.centeredText(mc.font, header, cx, top + 3, 0xFFFFFFFF);
        int gx = cx - COLUMNS * SLOT / 2;
        for (int i = 0; i < rows * COLUMNS && filled > 0; i++) {
            int sx = gx + (i % COLUMNS) * SLOT;
            int sy = top + 13 + (i / COLUMNS) * SLOT;
            if (i >= size) break;
            g.fill(sx, sy, sx + SLOT - 1, sy + SLOT - 1, 0x60808080);
            ItemStack stack = i < items.size() ? items.get(i) : ItemStack.EMPTY;
            if (!stack.isEmpty()) {
                g.item(stack, sx, sy);
                g.itemDecorations(mc.font, stack, sx, sy);
            }
        }
    }

    /** The looked-at block, when it holds a container. */
    private static BlockPos target(Minecraft mc) {
        if (!Config.get().containerPeekEnabled || mc.level == null || mc.player == null) return null;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockEntity be = mc.level.getBlockEntity(hit.getBlockPos());
        return be instanceof Container ? hit.getBlockPos() : null;
    }

    private static void ask(Minecraft mc) {
        if (!InventoryCopy.canFetch(mc) || InventoryCopy.busy()) return;
        long now = System.currentTimeMillis();
        // An answer can be lost when something else queries meanwhile: ask again after a while.
        if (waiting && now - askedAt < 3000) return;
        if (!waiting && now - askedAt < REFRESH_MS) return;
        BlockPos asked = pos;
        waiting = true;
        askedAt = now;
        mc.getConnection().getDebugQueryHandler().queryBlockEntityTag(asked, tag -> {
            if (!asked.equals(pos)) return;
            waiting = false;
            askedAt = System.currentTimeMillis();
            items = tag == null ? List.of() : read(tag);
        });
    }

    private static List<ItemStack> read(CompoundTag tag) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < size; i++) out.add(ItemStack.EMPTY);
        if (!(tag.get("Items") instanceof ListTag list)) return out;
        for (Tag entry : list) {
            if (!(entry instanceof CompoundTag c)) continue;
            int slot = c.getByteOr("Slot", (byte) 0) & 0xFF;
            ItemData.fromTag(c).result().filter(s -> !s.isEmpty()).ifPresent(s -> {
                while (out.size() <= slot) out.add(ItemStack.EMPTY);
                out.set(slot, s);
            });
        }
        if (out.size() > size) size = out.size();
        return out;
    }
}
