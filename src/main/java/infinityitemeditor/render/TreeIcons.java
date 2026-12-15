package infinityitemeditor.render;

import infinityitemeditor.InfinityItemEditor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The expand/collapse icons of textures/gui/treeview.png (9x9 each, 3 per row, sheet 32x32). */
public enum TreeIcons {
    COLLAPSED(0),
    EXPANDED(1);

    public static final Identifier ICONS = Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, "textures/gui/treeview.png");

    final int index;

    TreeIcons(int i) {
        this.index = i;
    }

    public int getIndex() {
        return index;
    }

    public void renderIcon(GuiGraphicsExtractor g, int x, int y) {
        g.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, (float) (9 * (index % 3)), (float) (9 * (index / 3)), 9, 9, 32, 32);
    }
}
