package infinityitemeditor.gui.screen;

import infinityitemeditor.gui.ParentScreen;
import infinityitemeditor.gui.widget.FireworkShow;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.FireworkExplosion;

import java.util.List;

/** The firework's 3D preview over the whole screen. */
public class FireworkPreviewScreen extends ParentScreen {
    private final FireworkShow show = new FireworkShow();
    private final boolean rocket;
    private final int flight;
    private final List<FireworkExplosion> explosions;

    public FireworkPreviewScreen(Screen parent, boolean rocket, int flight, List<FireworkExplosion> explosions) {
        super(Component.translatable("gui.fireworks.preview"), parent);
        this.rocket = rocket;
        this.flight = flight;
        this.explosions = List.copyOf(explosions);
    }

    @Override
    protected void init() {
        backButton(width / 2 - 50, height - 24, 100);
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        show.set(rocket, flight, explosions);
        show.render(g, font, 6, 18, width - 12, height - 18 - 30, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (show.mouseClicked(event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (show.mouseDragged(event.x(), event.y(), dx, dy)) return true;
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (show.mouseReleased(event.x(), event.y())) return true;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (show.mouseScrolled(mouseX, mouseY, scrollY)) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
