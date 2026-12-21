package infinityitemeditor.gui.widget;

import infinityitemeditor.compat.CompatWidget;
import infinityitemeditor.config.Config;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.style.StyleManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import com.mojang.serialization.DataResult;
import infinityitemeditor.core.ItemData;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A row of the 16 colors, like the one under the name field. A glowing mob takes its outline color
 * from its scoreboard team, so a click picks the team of that color (named by the glowTeamPattern
 * config, "LD_Color_%s" with the color code). The last cell removes the team.
 */
public class GlowPalette extends CompatWidget {
    private static final int CELL = 10;
    private static final String CODES = "0123456789abcdef";
    private static final ChatFormatting[] COLORS = java.util.Arrays.copyOf(ChatFormatting.values(), 16);

    private final Supplier<String> currentTeam;
    private final Consumer<String> onPick;

    /** @param onPick receives the team name, or null to remove the team */
    public GlowPalette(int x, int y, Supplier<String> currentTeam, Consumer<String> onPick) {
        super(x, y, (COLORS.length + 1) * CELL + 2, CELL, Component.empty());
        this.currentTeam = currentTeam;
        this.onPick = onPick;
    }

    /** A palette for a screen that edits an entity tag itself; picking a color turns Glowing on. */
    public static GlowPalette forTag(int x, int y, Supplier<CompoundTag> read, Consumer<CompoundTag> write) {
        return new GlowPalette(x, y, () -> read.get().getStringOr("Team", ""), team -> {
            CompoundTag tag = read.get();
            if (team == null) {
                tag.remove("Team");
            } else {
                tag.putString("Team", team);
                tag.putBoolean("Glowing", true);
            }
            write.accept(tag);
        });
    }

    public static int width() {
        return (COLORS.length + 1) * CELL + 2;
    }

    /** The team of the color with this code (0-9, a-f). */
    public static String teamFor(char code) {
        String pattern = Config.get().glowTeamPattern;
        if (pattern == null || pattern.isEmpty()) pattern = "LD_Color_%s";
        return pattern.replace("%s", String.valueOf(code));
    }

    /** The Team saved in the item's entity data, or an empty string. */
    public static String teamOf(ItemStack stack) {
        return ItemData.entityTag(stack).getStringOr("Team", "");
    }

    /** The item with this team in its entity data (null removes it); picking a team turns Glowing on. */
    public static DataResult<ItemStack> withTeam(ItemStack stack, String team) {
        CompoundTag tag = ItemData.entityTag(stack);
        if (team == null) {
            tag.remove("Team");
        } else {
            tag.putString("Team", team);
            // The outline only shows on a glowing entity.
            tag.putBoolean("Glowing", true);
        }
        return ItemData.withEntityData(stack, ItemData.entityType(stack, EntityTypes.PIG), tag);
    }

    private int clearX() {
        return getX() + COLORS.length * CELL + 2;
    }

    @Override
    protected void extractWidget(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        var font = GuiUtil.font();
        String team = currentTeam.get();
        g.text(font, Component.translatable("gui.entity.glowpalette"), getX(), getY() - 10, StyleManager.get().mutedColor());
        for (int i = 0; i < COLORS.length; i++) {
            int x = getX() + i * CELL;
            TextColor color = TextColor.fromLegacyFormat(COLORS[i]);
            String name = teamFor(CODES.charAt(i));
            g.fill(x, getY(), x + CELL - 1, getY() + CELL - 1, 0xFF000000 | (color == null ? 0xFFFFFF : color.getValue()));
            if (name.equals(team)) g.outline(x - 1, getY() - 1, CELL + 1, CELL + 1, 0xFFFFFFFF);
            if (GuiUtil.inside(mouseX, mouseY, x, getY(), CELL, CELL)) {
                g.outline(x - 1, getY() - 1, CELL + 1, CELL + 1, StyleManager.get().accentColor());
                g.setTooltipForNextFrame(font, Component.literal(name + "  " + COLORS[i].name().toLowerCase()), mouseX, mouseY);
            }
        }
        int cx = clearX();
        boolean hovered = GuiUtil.inside(mouseX, mouseY, cx, getY(), CELL, CELL);
        g.fill(cx, getY(), cx + CELL - 1, getY() + CELL - 1, hovered ? 0xFF603030 : 0xFF402020);
        g.text(font, Component.literal("x"), cx + 2, getY() + 1, 0xFFFF7777, false);
        if (hovered) {
            g.outline(cx - 1, getY() - 1, CELL + 1, CELL + 1, StyleManager.get().accentColor());
            g.setTooltipForNextFrame(font, Component.translatable("gui.glowpalette.clear"), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!visible || !isMouseOver(event.x(), event.y())) return false;
        if (GuiUtil.inside(event.x(), event.y(), clearX(), getY(), CELL, CELL)) {
            onPick.accept(null);
            return true;
        }
        int i = (int) ((event.x() - getX()) / CELL);
        if (i < 0 || i >= COLORS.length) return false;
        onPick.accept(teamFor(CODES.charAt(i)));
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
