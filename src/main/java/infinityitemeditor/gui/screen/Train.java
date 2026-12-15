package infinityitemeditor.gui.screen;

import infinityitemeditor.InfinityItemEditor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.concurrent.ThreadLocalRandom;

/**
 * The easter egg (the original's GuiTrain): press T in the editor and one of eight trains, in a
 * random color and at a random speed, drives along the top of the screen.
 */
final class Train {
    private static final String[] NAMES = {"one", "two", "three", "four", "five", "six", "seven", "eight"};
    /** Texture size of each train, drawn at a fifth of it as in the original. */
    private static final int TEX_W = 611, TEX_H = 71;

    final Identifier texture;
    final int color;
    final float speed;
    private final long start = System.currentTimeMillis();

    private Train(Identifier texture, int color, float speed) {
        this.texture = texture;
        this.color = color;
        this.speed = speed;
    }

    static Train random() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Identifier texture = Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, "textures/trains/train_" + NAMES[r.nextInt(NAMES.length)] + ".png");
        int color = 0xFF000000 | r.nextInt(0x1000000);
        return new Train(texture, color, r.nextInt(15) + 5);
    }

    /** Draws the train; returns false once it has left the screen. */
    boolean draw(GuiGraphicsExtractor g, int screenWidth) {
        float frames = (System.currentTimeMillis() - start) / (1000f / 60f);
        float pos = frames * speed - TEX_W;
        if (pos > screenWidth * 5) return false;
        int w = TEX_W / 5, h = TEX_H / 5;
        g.blit(RenderPipelines.GUI_TEXTURED, texture, (int) pos / 5, 1, 0, 0, w, h, w, h, color);
        return true;
    }
}
