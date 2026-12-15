package infinityitemeditor.render;

import infinityitemeditor.InfinityItemEditor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;

/** The NBT type icons of textures/gui/nbtsheet.png (16x16 each, 4 per row, sheet 64x64). */
public enum NBTIcons {
    BYTE(0),
    DOUBLE(1),
    FLOAT(2),
    INT(3),
    LONG(4),
    SHORT(5),
    STRING(6),
    COMPOUND_TAG(7),
    BYTE_ARRAY(8),
    INT_ARRAY(9),
    LIST(10),
    BOOLEAN(11),
    LONG_ARRAY(12),
    EMPTY(13);

    public static final Identifier ICONS = Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, "textures/gui/nbtsheet.png");

    final int index;

    NBTIcons(int i) {
        this.index = i;
    }

    public int getIndex() {
        return index;
    }

    /** The icon for a tag's type. */
    public static NBTIcons of(Tag tag) {
        return switch (tag) {
            case ByteTag b -> BYTE;
            case DoubleTag d -> DOUBLE;
            case FloatTag f -> FLOAT;
            case IntTag i -> INT;
            case LongTag l -> LONG;
            case ShortTag s -> SHORT;
            case StringTag s -> STRING;
            case CompoundTag c -> COMPOUND_TAG;
            case ByteArrayTag b -> BYTE_ARRAY;
            case IntArrayTag i -> INT_ARRAY;
            case ListTag l -> LIST;
            case LongArrayTag l -> LONG_ARRAY;
            default -> EMPTY;
        };
    }

    /** Draws the icon at full size (16x16). */
    public void renderIcon(GuiGraphicsExtractor g, int x, int y) {
        renderIcon(g, x, y, 16);
    }

    /** Draws the icon scaled to size x size. */
    public void renderIcon(GuiGraphicsExtractor g, int x, int y, int size) {
        // The sheet is 64x64 with 16px icons; drawing it at size/16 scale keeps the same cell.
        int sheet = 64 * size / 16;
        g.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, (float) (size * (index % 4)), (float) (size * (index / 4)), size, size, sheet, sheet);
    }
}
