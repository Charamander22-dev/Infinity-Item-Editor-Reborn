package infinityitemeditor.gui.screen;

import infinityitemeditor.gui.ParentScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.NumberSlider;
import infinityitemeditor.gui.widget.StyledToggle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Abilities;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Player capabilities: flight, and walking and flying speed. In creative mode flight works
 * anywhere; in singleplayer every setting is also applied on the integrated server, so it
 * works in survival too. On a server outside creative the server decides, and may undo it.
 */
public class PlayerScreen extends ParentScreen {
    private int nameplateY = -1;

    public PlayerScreen(@Nullable Screen parent) {
        super(Component.translatable("gui.player"), parent);
    }

    @Override
    protected void init() {
        if (minecraft.player == null) {
            backButton(width / 2 - 50, height - 24, 100);
            return;
        }
        Abilities ab = minecraft.player.getAbilities();
        int w = 200, x = width / 2 - w / 2, y = 40;
        add(new StyledToggle(x, y, w, 20, Component.translatable("gui.player.flight"), ab.mayfly, v -> apply(a -> {
            a.mayfly = v;
            if (!v) a.flying = false;
            else if (!minecraft.player.onGround()) a.flying = true;
        })));
        y += 24;
        add(new StyledToggle(x, y, w, 20, Component.translatable("gui.player.flying"), ab.flying, v -> apply(a -> {
            if (v) a.mayfly = true;
            a.flying = v;
        })));
        y += 24;
        add(new NumberSlider(x, y, w, 20, Component.translatable("gui.player.walkspeed"), 0.0, 1.0, ab.getWalkingSpeed(), 3,
                v -> apply(a -> a.setWalkingSpeed((float) v))));
        y += 24;
        add(new NumberSlider(x, y, w, 20, Component.translatable("gui.player.flyspeed"), 0.0, 1.0, ab.getFlyingSpeed(), 3,
                v -> apply(a -> a.setFlyingSpeed((float) v))));
        y += 34;
        // Your nameplate, saved to infinityitemeditor-data/players/<your uuid>.json.
        java.util.UUID self = minecraft.player.getUUID();
        net.minecraft.client.gui.components.EditBox plate = add(new net.minecraft.client.gui.components.EditBox(font, x, y, w, 18, Component.translatable("gui.player.nameplate")));
        plate.setMaxLength(256);
        String current = infinityitemeditor.players.PlayerInfo.getByUUID(self).getNamePlate();
        plate.setValue(current != null ? current : "");
        plate.setHint(Component.translatable("gui.player.nameplate").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        plate.setResponder(v -> infinityitemeditor.players.PlayerInfo.setNamePlate(self, v));
        nameplateY = y;
        // Your cape: a PNG in infinityitemeditor-data/capes, or a texture id.
        y += 34;
        net.minecraft.client.gui.components.EditBox cape = add(new net.minecraft.client.gui.components.EditBox(font, x, y, w, 18, Component.translatable("gui.player.cape")));
        cape.setMaxLength(256);
        String currentCape = infinityitemeditor.players.PlayerInfo.getByUUID(self).getCapeName();
        cape.setValue(currentCape != null ? currentCape : "");
        cape.setHint(Component.translatable("gui.player.cape.hint").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        cape.setResponder(v -> infinityitemeditor.players.PlayerInfo.setCape(self, v));
        y += 28;
        add(infinityitemeditor.gui.widget.StyledButton.of(x, y, w, 20, Component.translatable("gui.playerattributes"),
                () -> open(new PlayerAttributesScreen(this))));
        backButton(width / 2 - 50, height - 24, 100);
    }

    private void apply(Consumer<Abilities> change) {
        if (minecraft.player == null) return;
        change.accept(minecraft.player.getAbilities());
        minecraft.player.onUpdateAbilities();
        IntegratedServer server = minecraft.getSingleplayerServer();
        if (server != null) {
            java.util.UUID id = minecraft.player.getUUID();
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayer(id);
                if (sp != null) {
                    change.accept(sp.getAbilities());
                    sp.onUpdateAbilities();
                }
            });
        }
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (nameplateY >= 0) {
            g.text(font, Component.translatable("gui.player.nameplate"), width / 2 - 100, nameplateY - 10, StyleManager.get().mutedColor());
            g.text(font, Component.translatable("gui.player.cape"), width / 2 - 100, nameplateY + 24, StyleManager.get().mutedColor());
        }
        if (minecraft.player != null && !minecraft.player.isCreative() && !minecraft.hasSingleplayerServer()) {
            g.centeredText(font, Component.translatable("gui.player.serverwarning"), width / 2, 24, StyleManager.get().mutedColor());
        }
    }
}
