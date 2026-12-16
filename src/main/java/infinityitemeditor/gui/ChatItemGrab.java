package infinityitemeditor.gui;

import infinityitemeditor.compat.McCompat;
import infinityitemeditor.core.ItemActions;
import infinityitemeditor.tabs.ModTabs;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import com.mojang.blaze3d.platform.InputConstants;

/**
 * Takes the item shown by a chat hover (such as "[Trident]" in "Gave 1 [Trident]"):
 * with chat open and the mouse on it, right or middle click (or Ctrl+N) gives it,
 * Shift + right click (or Ctrl+K) saves it to the Saved Items tab.
 */
public final class ChatItemGrab {
    private static final int RIGHT = 1;
    private static final int MIDDLE = 2;
    private static int mouseX = -1;
    private static int mouseY = -1;

    private ChatItemGrab() {
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            McCompat.afterExtract(screen, (s, g, mx, my) -> {
                mouseX = mx;
                mouseY = my;
            });
            ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
                int button = event.button();
                if (button != RIGHT && button != MIDDLE) return true;
                ItemStack stack = itemAt(mc, (int) event.x(), (int) event.y());
                if (stack == null) return true;
                take(mc, stack, button == RIGHT && event.hasShiftDown());
                return false;
            });
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, key) -> {
                if (!key.hasControlDown()) return true;
                boolean give = key.key() == InputConstants.KEY_N;
                boolean save = key.key() == InputConstants.KEY_K;
                if (!give && !save) return true;
                ItemStack stack = itemAt(mc, mouseX, mouseY);
                if (stack == null) return true;
                take(mc, stack, save);
                return false;
            });
        });
    }

    private static void take(Minecraft mc, ItemStack stack, boolean save) {
        if (mc.player == null) return;
        if (save) {
            ModTabs.toggleSaved(stack);
        } else if (ItemActions.give(stack)) {
            mc.player.sendOverlayMessage(Component.translatable("gui.chatitem.taken", stack.getHoverName()));
        }
    }

    /** The item of the chat hover under the given point, or null. */
    public static ItemStack itemAt(Minecraft mc, int x, int y) {
        if (x < 0 || y < 0) return null;
        HoverFinder finder = new HoverFinder(mc.font, x, y);
        mc.gui.hud.getChat().captureClickableText(finder, mc.getWindow().getGuiScaledHeight(),
                mc.gui.hud.getGuiTicks(), ChatComponent.DisplayMode.FOREGROUND);
        if (finder.result instanceof HoverEvent.ShowItem(var template)) {
            ItemStack stack = template.create();
            return stack.isEmpty() ? null : stack;
        }
        return null;
    }

    /** As vanilla's clickable style finder, but keeps any style that shows an item on hover. */
    private static final class HoverFinder implements ActiveTextCollector {
        private final Font font;
        private final int testX;
        private final int testY;
        private ActiveTextCollector.Parameters parameters = new ActiveTextCollector.Parameters(new Matrix3x2f());
        private HoverEvent result;

        HoverFinder(Font font, int testX, int testY) {
            this.font = font;
            this.testX = testX;
            this.testY = testY;
        }

        @Override
        public ActiveTextCollector.Parameters defaultParameters() {
            return parameters;
        }

        @Override
        public void defaultParameters(ActiveTextCollector.Parameters newParameters) {
            parameters = newParameters;
        }

        @Override
        public void accept(TextAlignment alignment, int anchorX, int y, ActiveTextCollector.Parameters params, FormattedCharSequence text) {
            int leftX = alignment.calculateLeft(anchorX, font, text);
            GuiTextRenderState state = new GuiTextRenderState(font, text, params.pose(), leftX, y,
                    ARGB.white(params.opacity()), 0, true, true, params.scissor());
            ActiveTextCollector.findElementUnderCursor(state, testX, testY, (Style style) -> {
                if (style.getHoverEvent() instanceof HoverEvent.ShowItem) result = style.getHoverEvent();
            });
        }

        @Override
        public void acceptScrolling(Component message, int centerX, int left, int right, int top, int bottom, ActiveTextCollector.Parameters params) {
            defaultScrollingHelper(message, centerX, left, right, top, bottom, font.width(message), 9, params);
        }
    }
}
