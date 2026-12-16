package infinityitemeditor.core;

import net.minecraft.world.item.DyeColor;

/**
 * The colors of the dyes: the tint used on banners, beds and shulker boxes, and the firework
 * color. Newer Minecraft versions moved these off {@link DyeColor}, so the values are kept here.
 */
public final class DyeColors {
    private DyeColors() {
    }

    /** By dye id (white, orange, ... black). */
    private static final int[] TEXTURE = {
            0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
            0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21
    };

    private static final int[] FIREWORK = {
            0xF0F0F0, 0xEB8844, 0xC354CD, 0x6689D3, 0xDECF2A, 0x41CD34, 0xD88198, 0x434343,
            0xABABAB, 0x287697, 0x7B2FBE, 0x253192, 0x51301A, 0x3B511A, 0xB3312C, 0x1E1B1B
    };

    /** The opaque ARGB tint of the dye. */
    public static int texture(DyeColor color) {
        return 0xFF000000 | TEXTURE[color.getId()];
    }

    /** The RGB firework color of the dye. */
    public static int firework(DyeColor color) {
        return FIREWORK[color.getId()];
    }
}
