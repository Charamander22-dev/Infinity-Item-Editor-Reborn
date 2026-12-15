package infinityitemeditor.render.tile;

import infinityitemeditor.InfinityItemEditor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * A nine-slice tile sheet (the original's Tileset): corners, edges and a repeated tile, used
 * to draw a grid of item slots in one framed block. The sheet is 32x32.
 */
public class Tileset {
    public static final Tileset SLOT = new Tileset(Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, "textures/gui/slot.png"), 18, 1, 5);

    private final Identifier texture;
    private final int size;
    private final int spacing;
    private final int borderSize;

    public Tileset(Identifier texture, int size, int spacing, int borderSize) {
        this.texture = texture;
        this.size = size;
        this.spacing = spacing;
        this.borderSize = borderSize;
    }

    public Identifier getTexture() {
        return texture;
    }

    public int getSize() {
        return size;
    }

    public int getSpacing() {
        return spacing;
    }

    public int getBorderSize() {
        return borderSize;
    }

    private void part(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h, int color) {
        g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, (float) u, (float) v, w, h, 32, 32, color);
    }

    /** Draws xCount by yCount tiles with their frame, tinted (ARGB). Tile (c, r) starts at x+border+c*size. */
    public void renderTiles(GuiGraphicsExtractor g, int x, int y, int xCount, int yCount, int color) {
        int mainX = x + borderSize;
        int mainY = y + borderSize;
        int mainEndX = mainX + size * xCount;
        int mainEndY = mainY + size * yCount;
        int borderOffset = borderSize + size + spacing * 2;
        int tileOffset = borderSize + spacing;

        part(g, x, y, 0, 0, borderSize, borderSize, color);
        part(g, mainEndX, y, borderOffset, 0, borderSize, borderSize, color);
        part(g, x, mainEndY, 0, borderOffset, borderSize, borderSize, color);
        part(g, mainEndX, mainEndY, borderOffset, borderOffset, borderSize, borderSize, color);

        for (int row = 0; row < yCount; row++) {
            part(g, x, mainY + size * row, 0, tileOffset, borderSize, size, color);
            part(g, mainEndX, mainY + size * row, borderOffset, tileOffset, borderSize, size, color);
            for (int column = 0; column < xCount; column++) {
                if (row == 0) {
                    part(g, mainX + size * column, y, tileOffset, 0, size, borderSize, color);
                    part(g, mainX + size * column, mainEndY, tileOffset, borderOffset, size, borderSize, color);
                }
                part(g, mainX + size * column, mainY + size * row, tileOffset, tileOffset, size, size, color);
            }
        }
    }
}
