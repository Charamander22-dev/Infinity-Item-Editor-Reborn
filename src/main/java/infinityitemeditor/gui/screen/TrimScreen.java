package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.ItemEditScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.ScrollList;
import infinityitemeditor.gui.widget.StyledButton;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Armor trims: pick a pattern and a material. Any item can carry a trim; it is drawn on
 * armor that the game renders with trims, and listed in the tooltip of anything else.
 */
public class TrimScreen extends ItemEditScreen {
    private @Nullable Holder<TrimPattern> pattern;
    private @Nullable Holder<TrimMaterial> material;

    public TrimScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.trim"), parent, session);
        ArmorTrim trim = stack().get(DataComponents.TRIM);
        if (trim != null) {
            pattern = trim.pattern();
            material = trim.material();
        }
    }

    @Override
    protected void init() {
        previewX = width / 2 - 32;
        previewY = 22;
        previewScale = 4;
        int listTop = 102;
        int half = (width - 30) / 2;
        int listH = height - listTop - 56;
        List<Holder<TrimPattern>> patterns = ItemData.holders(Registries.TRIM_PATTERN);
        List<Holder<TrimMaterial>> materials = ItemData.holders(Registries.TRIM_MATERIAL);
        ScrollList<Holder<TrimPattern>> patternList = add(new ScrollList<>(10, listTop, half, listH, 12, (g, p, i, x, y, w, h, hovered, mx, my) -> {
            boolean sel = p.equals(pattern);
            if (sel) g.fill(x, y, x + w, y + h, 0x60FFFFFF);
            else if (hovered) g.fill(x, y, x + w, y + h, 0x30FFFFFF);
            g.text(font, p.value().description(), x + 3, y + 2, 0xFFFFFFFF);
        }, (p, i, event, lx) -> {
            pattern = p;
            write();
        }));
        patternList.setEntries(patterns);
        ScrollList<Holder<TrimMaterial>> materialList = add(new ScrollList<>(20 + half, listTop, half, listH, 12, (g, m, i, x, y, w, h, hovered, mx, my) -> {
            boolean sel = m.equals(material);
            if (sel) g.fill(x, y, x + w, y + h, 0x60FFFFFF);
            else if (hovered) g.fill(x, y, x + w, y + h, 0x30FFFFFF);
            g.text(font, m.value().description(), x + 3, y + 2, 0xFFFFFFFF);
        }, (m, i, event, lx) -> {
            material = m;
            write();
        }));
        materialList.setEntries(materials);
        add(StyledButton.of(width / 2 - 75, height - 50, 150, 20, Component.translatable("gui.trim.remove"), () -> {
            pattern = null;
            material = null;
            setComponent(DataComponents.TRIM, null);
        }));
        addFooter();
    }

    private void write() {
        if (pattern != null && material != null) {
            setComponent(DataComponents.TRIM, new ArmorTrim(material, pattern));
        }
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContentAbove(g, mouseX, mouseY, partialTick);
        int muted = StyleManager.get().mutedColor();
        int half = (width - 30) / 2;
        g.text(font, Component.translatable("gui.trim.pattern"), 10, 92, muted);
        g.text(font, Component.translatable("gui.trim.material"), 20 + half, 92, muted);
        if (pattern == null || material == null) {
            g.centeredText(font, Component.translatable("gui.trim.choose").withStyle(ChatFormatting.YELLOW), width / 2, 80, 0xFFFFFFFF);
        }
        if (!stack().has(DataComponents.EQUIPPABLE)) {
            g.centeredText(font, Component.translatable("gui.trim.notarmor"), width / 2, height - 62, muted);
        }
    }

    @Override
    protected void onStackChanged() {
        ArmorTrim trim = stack().get(DataComponents.TRIM);
        pattern = trim != null ? trim.pattern() : null;
        material = trim != null ? trim.material() : null;
    }

    static ItemStack withTrim(ItemStack stack, Holder<TrimMaterial> material, Holder<TrimPattern> pattern) {
        ItemStack copy = stack.copy();
        copy.set(DataComponents.TRIM, new ArmorTrim(material, pattern));
        return copy;
    }
}
