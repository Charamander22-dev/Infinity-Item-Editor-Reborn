package infinityitemeditor.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import infinityitemeditor.core.DyeColors;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.NumberSlider;
import infinityitemeditor.gui.widget.ScrollList;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.gui.widget.StyledCycle;
import infinityitemeditor.gui.widget.StyledToggle;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

import java.util.ArrayList;
import java.util.List;

/**
 * Fireworks with a GUI. A rocket has a flight duration and a list of explosions; a firework star
 * (or any other item, in star mode) has one explosion. Each explosion has a shape, colors, fade
 * colors (dye swatches or any custom color), a trail and a twinkle.
 */
public class FireworkScreen extends ItemEditScreen {
    private static final int SWATCH = 12;
    private final boolean rocket;
    private final List<FireworkExplosion> explosions = new ArrayList<>();
    private int flight;
    private int selected;
    private int editX, colorsY, fadeY, swatchW;
    private ScrollList<Integer> list;
    /** The live 3D preview, kept across rebuilds so it does not restart on every click. */
    private final infinityitemeditor.gui.widget.FireworkShow show = new infinityitemeditor.gui.widget.FireworkShow();
    private int showX, showY, showW, showH;

    public FireworkScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.fireworks"), parent, session);
        Fireworks fw = stack().get(DataComponents.FIREWORKS);
        FireworkExplosion star = stack().get(DataComponents.FIREWORK_EXPLOSION);
        rocket = fw != null || (star == null && stack().is(Items.FIREWORK_ROCKET));
        if (rocket) {
            if (fw != null) {
                flight = fw.flightDuration();
                explosions.addAll(fw.explosions());
            } else {
                flight = 1;
            }
        } else {
            explosions.add(star != null ? star : FireworkExplosion.DEFAULT);
        }
    }

    private FireworkExplosion current() {
        return explosions.isEmpty() ? FireworkExplosion.DEFAULT : explosions.get(Math.min(selected, explosions.size() - 1));
    }

    private void setCurrent(FireworkExplosion explosion) {
        if (explosions.isEmpty()) {
            explosions.add(explosion);
            selected = 0;
        } else {
            explosions.set(Math.min(selected, explosions.size() - 1), explosion);
        }
        write();
    }

    private void write() {
        if (rocket) {
            setComponent(DataComponents.FIREWORKS, new Fireworks(flight, List.copyOf(explosions)));
        } else {
            setComponent(DataComponents.FIREWORK_EXPLOSION, current());
        }
        if (list != null) refreshList();
    }

    private static FireworkExplosion with(FireworkExplosion e, FireworkExplosion.Shape shape, IntList colors, IntList fade, boolean trail, boolean twinkle) {
        return new FireworkExplosion(shape, new IntArrayList(colors), new IntArrayList(fade), trail, twinkle);
    }

    private void refreshList() {
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < explosions.size(); i++) indices.add(i);
        list.setEntries(indices);
    }

    @Override
    protected void init() {
        previewX = 10;
        previewY = 20;
        int y = 24;
        list = null;
        if (rocket) {
            add(NumberSlider.ofInt(50, y, 160, 20, Component.translatable("gui.fireworks.flight"), 0, 255, flight, v -> {
                flight = v;
                write();
            }));
            int listW = 150, listTop = 58, listH = height - listTop - 80;
            list = add(new ScrollList<>(10, listTop, listW, listH, 14, (g, index, i, x, ly, w, h, hovered, mx, my) -> {
                if (index >= explosions.size()) return;
                FireworkExplosion e = explosions.get(index);
                if (index == selected) g.fill(x, ly, x + w, ly + h, 0x60FFFFFF);
                else if (hovered) g.fill(x, ly, x + w, ly + h, 0x30FFFFFF);
                int cx = x + 2;
                for (int c = 0; c < Math.min(4, e.colors().size()); c++) {
                    g.fill(cx, ly + 3, cx + 7, ly + 10, 0xFF000000 | e.colors().getInt(c));
                    cx += 8;
                }
                g.text(font, GuiUtil.ellipsize(font, Component.literal((index + 1) + ". ").append(e.shape().getName()), w - 40), x + 36, ly + 3, 0xFFFFFFFF);
            }, (index, i, event, lx) -> {
                if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                    explosions.remove((int) index);
                    selected = Math.max(0, Math.min(selected, explosions.size() - 1));
                    write();
                    rebuildWidgets();
                } else {
                    selected = index;
                    rebuildWidgets();
                }
            }));
            refreshList();
            int by = listTop + listH + 4, bw = (listW - 8) / 3;
            add(StyledButton.of(10, by, bw, 20, Component.translatable("gui.fireworks.add"), () -> {
                explosions.add(FireworkExplosion.DEFAULT);
                selected = explosions.size() - 1;
                write();
                rebuildWidgets();
            }));
            add(StyledButton.of(14 + bw, by, bw, 20, Component.literal("⧉"), () -> {
                if (explosions.isEmpty()) return;
                explosions.add(selected + 1, current());
                selected++;
                write();
                rebuildWidgets();
            })).tooltip(Component.translatable("gui.form.duplicate"));
            add(StyledButton.of(18 + bw * 2, by, bw, 20, Component.literal("✕"), () -> {
                if (explosions.isEmpty()) return;
                explosions.remove(selected);
                selected = Math.max(0, Math.min(selected, explosions.size() - 1));
                write();
                rebuildWidgets();
            })).tooltip(Component.translatable("gui.form.delete"));
            editX = 10 + listW + 14;
        } else {
            editX = 50;
        }

        int ew = Math.min(260, width - editX - 10);
        // The 3D preview: beside the editor when there is room, and always full screen on request.
        showX = editX + ew + 10;
        showY = 24;
        showW = width - 10 - showX;
        showH = height - 30 - showY;
        if (showW < 100 || showH < 80) showW = 0;
        add(StyledButton.of(width - 94, 2, 90, 16, Component.translatable("gui.fireworks.preview.open"),
                () -> open(new FireworkPreviewScreen(this, rocket, flight, explosions))))
                .tooltip(Component.translatable("gui.fireworks.preview.open.tooltip"));

        if (rocket && explosions.isEmpty()) {
            addFooter();
            return;
        }
        FireworkExplosion e = current();
        int ey = rocket ? 58 : 46;
        add(new StyledCycle<>(editX, ey, ew, 20, Component.translatable("gui.fireworks.shape"), List.of(FireworkExplosion.Shape.values()), e.shape(),
                FireworkExplosion.Shape::getName, s -> {
            FireworkExplosion c = current();
            setCurrent(with(c, s, c.colors(), c.fadeColors(), c.hasTrail(), c.hasTwinkle()));
        }));
        int half = (ew - 4) / 2;
        add(new StyledToggle(editX, ey + 24, half, 20, Component.translatable("gui.fireworks.trail"), e.hasTrail(), v -> {
            FireworkExplosion c = current();
            setCurrent(with(c, c.shape(), c.colors(), c.fadeColors(), v, c.hasTwinkle()));
        }));
        add(new StyledToggle(editX + half + 4, ey + 24, ew - half - 4, 20, Component.translatable("gui.fireworks.twinkle"), e.hasTwinkle(), v -> {
            FireworkExplosion c = current();
            setCurrent(with(c, c.shape(), c.colors(), c.fadeColors(), c.hasTrail(), v));
        }));
        swatchW = Math.max(SWATCH, Math.min(18, (ew - 30) / 16));
        colorsY = ey + 60;
        fadeY = colorsY + 64;
        addHexField(editX, colorsY + 34, false);
        addHexField(editX, fadeY + 34, true);
        addFooter();
    }

    /** A custom color field and its Add button, for colors no dye has. */
    private void addHexField(int x, int y, boolean fade) {
        EditBox box = add(new EditBox(font, x, y, 80, 16, Component.literal("#RRGGBB")));
        box.setHint(Component.literal("#RRGGBB").withStyle(ChatFormatting.DARK_GRAY));
        box.setMaxLength(10);
        add(StyledButton.of(x + 84, y - 1, 60, 18, Component.translatable("gui.fireworks.addcolor"), () -> {
            Integer rgb = ColorScreen.parseColor(box.getValue());
            if (rgb == null) {
                showError("Not a color: use #RRGGBB, 0xRRGGBB or a number");
                return;
            }
            addColor(rgb, fade);
        }));
    }

    private void addColor(int rgb, boolean fade) {
        FireworkExplosion c = current();
        IntList colors = new IntArrayList(fade ? c.fadeColors() : c.colors());
        colors.add(rgb & 0xFFFFFF);
        setCurrent(fade ? with(c, c.shape(), c.colors(), colors, c.hasTrail(), c.hasTwinkle())
                : with(c, c.shape(), colors, c.fadeColors(), c.hasTrail(), c.hasTwinkle()));
    }

    private void removeColor(int index, boolean fade) {
        FireworkExplosion c = current();
        IntList colors = new IntArrayList(fade ? c.fadeColors() : c.colors());
        if (index < 0 || index >= colors.size()) return;
        colors.removeInt(index);
        setCurrent(fade ? with(c, c.shape(), c.colors(), colors, c.hasTrail(), c.hasTwinkle())
                : with(c, c.shape(), colors, c.fadeColors(), c.hasTrail(), c.hasTwinkle()));
    }

    @Override
    protected void onStackChanged() {
        if (list != null) refreshList();
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        var style = StyleManager.get();
        if (showW > 0) {
            show.set(rocket, flight, explosions);
            show.render(g, font, showX, showY, showW, showH, mouseX, mouseY);
        }
        if (rocket) {
            g.text(font, Component.translatable("gui.fireworks.explosions", explosions.size()), 10, 48, style.mutedColor());
            if (explosions.isEmpty()) {
                g.text(font, Component.translatable("gui.fireworks.none").withStyle(ChatFormatting.YELLOW), 174, 62, 0xFFFFFFFF);
                return;
            }
        }
        FireworkExplosion e = current();
        Component hovered = null;
        hovered = colorSection(g, Component.translatable("gui.fireworks.colors"), colorsY, e.colors(), mouseX, mouseY, hovered);
        hovered = colorSection(g, Component.translatable("gui.fireworks.fade"), fadeY, e.fadeColors(), mouseX, mouseY, hovered);
        if (hovered != null) g.setTooltipForNextFrame(font, hovered, mouseX, mouseY);
    }

    /** A label, the 16 dye swatches, then the chosen colors as chips. */
    private Component colorSection(GuiGraphicsExtractor g, Component label, int y, IntList colors, int mouseX, int mouseY, Component hovered) {
        g.text(font, label, editX, y - 10, StyleManager.get().mutedColor());
        DyeColor[] dyes = DyeColor.values();
        for (int i = 0; i < dyes.length; i++) {
            int x = editX + i * (swatchW + 2);
            int rgb = DyeColors.firework(dyes[i]);
            boolean on = colors.contains(rgb);
            boolean over = GuiUtil.inside(mouseX, mouseY, x, y, swatchW, SWATCH);
            g.fill(x - 1, y - 1, x + swatchW + 1, y + SWATCH + 1, on ? 0xFFFFFFFF : over ? 0xFFA0A0A0 : 0xFF000000);
            g.fill(x, y, x + swatchW, y + SWATCH, 0xFF000000 | rgb);
            if (over) hovered = Component.translatable("color.minecraft." + dyes[i].getName()).append(Component.translatable("gui.fireworks.swatchhelp").withStyle(ChatFormatting.GRAY));
        }
        int cx = editX, cy = y + SWATCH + 4;
        for (int i = 0; i < colors.size(); i++) {
            boolean over = GuiUtil.inside(mouseX, mouseY, cx, cy, 10, 10);
            g.fill(cx - 1, cy - 1, cx + 11, cy + 11, over ? 0xFFFF5555 : 0xFF000000);
            g.fill(cx, cy, cx + 10, cy + 10, 0xFF000000 | colors.getInt(i));
            if (over) hovered = Component.literal(String.format("#%06X", colors.getInt(i) & 0xFFFFFF)).append(Component.translatable("gui.fireworks.chiphelp").withStyle(ChatFormatting.GRAY));
            cx += 12;
            if (cx + 10 > width - 10) break;
        }
        if (colors.isEmpty()) g.text(font, Component.translatable("gui.fireworks.nocolors"), editX, cy + 1, 0xFF707070);
        return hovered;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (showW > 0 && show.mouseDragged(event.x(), event.y(), dx, dy)) return true;
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (showW > 0 && show.mouseReleased(event.x(), event.y())) return true;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (showW > 0 && show.mouseScrolled(mouseX, mouseY, scrollY)) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (showW > 0 && show.mouseClicked(event.x(), event.y())) return true;
        if (!(rocket && explosions.isEmpty())) {
            for (boolean fade : new boolean[]{false, true}) {
                int y = fade ? fadeY : colorsY;
                IntList colors = fade ? current().fadeColors() : current().colors();
                DyeColor[] dyes = DyeColor.values();
                for (int i = 0; i < dyes.length; i++) {
                    int x = editX + i * (swatchW + 2);
                    if (GuiUtil.inside(event.x(), event.y(), x, y, swatchW, SWATCH)) {
                        int rgb = DyeColors.firework(dyes[i]);
                        int at = colors.indexOf(rgb);
                        if (at >= 0) removeColor(at, fade);
                        else addColor(rgb, fade);
                        return true;
                    }
                }
                int cx = editX, cy = y + SWATCH + 4;
                for (int i = 0; i < colors.size(); i++) {
                    if (GuiUtil.inside(event.x(), event.y(), cx, cy, 10, 10)) {
                        removeColor(i, fade);
                        return true;
                    }
                    cx += 12;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
