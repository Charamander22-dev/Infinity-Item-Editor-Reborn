package infinityitemeditor.gui.screen;

import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.GuiUtil;
import infinityitemeditor.gui.ParentScreen;
import infinityitemeditor.gui.style.StyleManager;
import infinityitemeditor.gui.widget.NumberSlider;
import infinityitemeditor.gui.widget.ScrollList;
import infinityitemeditor.gui.widget.StyledButton;
import infinityitemeditor.gui.widget.StyledCycle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Your own attributes (health, speed, reach, scale, gravity...): base values and modifiers, set with
 * buttons and sliders. The changes go through the server's own /attribute command, sent for you, so
 * they work on any server that lets you run it (operators, or cheats on in singleplayer). Without
 * that permission the screen only shows the values.
 */
public class PlayerAttributesScreen extends ParentScreen {
    private static final int ROW = 20;
    private static String search = "";
    private static @Nullable Holder<Attribute> selected;
    private static String amountText = "1";
    private static String idText = "";
    private static AttributeModifier.Operation operation = AttributeModifier.Operation.ADD_VALUE;

    private ScrollList<Holder<Attribute>> list;
    private ScrollList<AttributeModifier> modifiers;
    private EditBox baseBox;
    private double savedScroll;
    private int panelX, panelY;

    public PlayerAttributesScreen(@Nullable Screen parent) {
        super(Component.translatable("gui.playerattributes"), parent);
    }

    /** True when the server sent you the /attribute command: it only sends the commands you may run. */
    public static boolean allowed() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        return mc.getConnection() != null && mc.getConnection().getCommands().getRoot().getChild("attribute") != null;
    }

    private @Nullable AttributeInstance instance(Holder<Attribute> attribute) {
        return minecraft.player == null ? null : minecraft.player.getAttribute(attribute);
    }

    private List<Holder<Attribute>> attributes() {
        List<Holder<Attribute>> out = new ArrayList<>();
        String q = search.toLowerCase(Locale.ROOT).trim();
        for (Holder<Attribute> a : ItemData.holders(Registries.ATTRIBUTE)) {
            if (instance(a) == null) continue;
            String text = (Component.translatable(a.value().getDescriptionId()).getString() + " " + ItemData.holderId(a)).toLowerCase(Locale.ROOT);
            if (!q.isEmpty() && !text.contains(q)) continue;
            out.add(a);
        }
        out.sort(Comparator.comparing(a -> Component.translatable(a.value().getDescriptionId()).getString()));
        return out;
    }

    @Override
    protected void init() {
        if (minecraft.player == null) {
            backButton(width / 2 - 50, height - 24, 100);
            return;
        }
        boolean ok = allowed();
        int listW = Math.min(240, width / 2 - 14);
        EditBox box = add(new EditBox(font, 10, 34, listW, 18, Component.translatable("gui.wheel.search")));
        box.setHint(Component.translatable("gui.wheel.search").withStyle(ChatFormatting.DARK_GRAY));
        box.setValue(search);
        box.setResponder(v -> {
            search = v;
            list.setEntries(attributes());
        });
        list = add(new ScrollList<>(10, 56, listW, height - 56 - 30, ROW, this::renderRow, (a, i, event, lx) -> {
            savedScroll = list.getScroll();
            selected = a;
            rebuildWidgets();
        }));
        list.setEntries(attributes());
        list.setScroll(savedScroll);

        panelX = 10 + listW + 10;
        panelY = 34;
        int pw = width - panelX - 10;
        Holder<Attribute> a = selected;
        AttributeInstance inst = a == null ? null : instance(a);
        if (a != null && inst != null) {
            String id = ItemData.holderId(a);
            int y = panelY + 46;
            // Base value: a box, plus a slider when the range is small enough to slide.
            double min = a.value() instanceof RangedAttribute r ? r.getMinValue() : -1024;
            double max = a.value() instanceof RangedAttribute r ? r.getMaxValue() : 1024;
            baseBox = add(new EditBox(font, panelX, y + 1, 70, 18, Component.translatable("gui.playerattributes.base")));
            baseBox.setMaxLength(32);
            baseBox.setValue(plain(inst.getBaseValue()));
            baseBox.setResponder(v -> baseBox.setTextColor(parse(v) != null ? 0xFFE0E0E0 : 0xFFFF5555));
            if (max - min <= 4096) {
                int decimals = max - min <= 2 ? 3 : max - min <= 64 ? 2 : 1;
                NumberSlider slider = add(new NumberSlider(panelX + 74, y, pw - 74, 20, Component.translatable("gui.playerattributes.base"),
                        min, max, inst.getBaseValue(), decimals, v -> baseBox.setValue(plain(v))));
                slider.active = ok;
            }
            y += 24;
            int bw = (pw - 8) / 3;
            gated(StyledButton.of(panelX, y, bw, 20, Component.translatable("gui.playerattributes.setbase"), this::pressSetBase), ok);
            gated(StyledButton.of(panelX + bw + 4, y, bw, 20, Component.translatable("gui.playerattributes.resetbase"), () -> send(id, "base reset")), ok)
                    .tooltip(Component.translatable("gui.playerattributes.resetbase.tooltip"));
            add(StyledButton.of(panelX + 2 * bw + 8, y, bw, 20, Component.translatable("gui.playerattributes.default"),
                    () -> baseBox.setValue(plain(a.value().getDefaultValue()))));
            y += 34;

            // Modifiers on the attribute; clicking one removes it.
            int modH = Math.max(ROW * 2 + 4, height - y - 30 - 58);
            modifiers = add(new ScrollList<>(panelX, y, pw, modH, ROW, this::renderModifier, (m, i, event, lx) -> {
                if (ok) send(id, "modifier remove " + m.id());
            }));
            modifiers.setEntries(new ArrayList<>(inst.getModifiers()));
            y += modH + 4;

            int third = (pw - 8) / 3;
            EditBox amount = add(new EditBox(font, panelX, y + 1, third, 18, Component.translatable("attribute.amount._", "")));
            amount.setMaxLength(32);
            amount.setValue(amountText);
            amount.setHint(Component.literal("Amount").withStyle(ChatFormatting.DARK_GRAY));
            amount.setResponder(v -> {
                amountText = v;
                amount.setTextColor(parse(v) != null ? 0xFFE0E0E0 : 0xFFFF5555);
            });
            add(new StyledCycle<>(panelX + third + 4, y, third, 20, Component.translatable("gui.attribute.operation"), List.of(AttributeModifier.Operation.values()), operation,
                    o -> Component.literal(o.getSerializedName()), o -> operation = o));
            gated(StyledButton.of(panelX + 2 * third + 8, y, third, 20, Component.translatable("gui.playerattributes.addmodifier"), () -> {
                Double v = parse(amountText);
                if (v == null) {
                    showError("Amount is not a number");
                    return;
                }
                Identifier mid;
                if (idText.isBlank()) {
                    String path = a.unwrapKey().map(k -> k.identifier().getPath()).orElse("attribute").replace('/', '_');
                    mid = Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, path + "_" + UUID.randomUUID().toString().substring(0, 8));
                } else {
                    mid = Identifier.tryParse(idText.trim());
                    if (mid == null) {
                        showError("Invalid modifier id: " + idText);
                        return;
                    }
                }
                send(id, "modifier add " + mid + " " + plain(v) + " " + operation.getSerializedName());
            }), ok);
            y += 24;
            EditBox idBox = add(new EditBox(font, panelX, y + 1, pw, 18, Component.translatable("gui.attribute.id")));
            idBox.setMaxLength(256);
            idBox.setValue(idText);
            idBox.setHint(Component.translatable("gui.attribute.id.hint").withStyle(ChatFormatting.DARK_GRAY));
            idBox.setResponder(v -> {
                idText = v;
                idBox.setTextColor(v.isBlank() || Identifier.tryParse(v.trim()) != null ? 0xFFE0E0E0 : 0xFFFF5555);
            });
        }
        backButton(width / 2 - 50, height - 24, 100);
    }

    /** Picks the attribute the screen shows when it next opens. */
    public static void select(@Nullable Holder<Attribute> attribute) {
        selected = attribute;
    }

    public void setBaseText(String text) {
        if (baseBox != null) baseBox.setValue(text);
    }

    /** The Set base button: sends the typed base value of the picked attribute. */
    public void pressSetBase() {
        if (selected == null || baseBox == null) return;
        Double v = parse(baseBox.getValue());
        if (v == null) {
            showError("Base value is not a number");
            return;
        }
        send(ItemData.holderId(selected), "base set " + plain(v));
    }

    private StyledButton gated(StyledButton button, boolean ok) {
        add(button);
        button.active = ok;
        if (!ok) button.tooltip(Component.translatable("gui.playerattributes.denied"));
        return button;
    }

    /** Runs /attribute on yourself, by UUID so no selector permission is needed. */
    private void send(String attributeId, String rest) {
        if (minecraft.player == null || minecraft.getConnection() == null) return;
        if (!allowed()) {
            showError(Component.translatable("gui.playerattributes.denied").getString());
            return;
        }
        if (!infinityitemeditor.core.ServerGuard.allowCommand()) {
            showError(Component.translatable("gui.serverguard.slow").getString());
            return;
        }
        String command = "attribute " + minecraft.player.getUUID() + " " + attributeId + " " + rest;
        minecraft.getConnection().sendCommand(command);
        showOk(Component.literal("/" + command));
    }

    private static @Nullable Double parse(String text) {
        try {
            double v = Double.parseDouble(text.trim());
            return Double.isFinite(v) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** A number as the command reads it: no exponent, no trailing zeros. */
    private static String plain(double v) {
        String s = BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
        return s.equals("-0") ? "0" : s;
    }

    private static String format(double v) {
        return net.minecraft.world.item.component.ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(v);
    }

    private void renderRow(GuiGraphicsExtractor g, Holder<Attribute> a, int index, int x, int y, int w, int h, boolean hovered, int mx, int my) {
        AttributeInstance inst = instance(a);
        if (inst == null) return;
        boolean isSelected = a.equals(selected);
        if (isSelected) g.fill(x, y, x + w, y + h, 0x40FFFFFF);
        else if (hovered) g.fill(x, y, x + w, y + h, 0x20FFFFFF);
        String value = format(inst.getValue());
        boolean changed = Math.abs(inst.getBaseValue() - a.value().getDefaultValue()) > 1e-9 || !inst.getModifiers().isEmpty();
        int valueW = font.width(value);
        String name = Component.translatable(a.value().getDescriptionId()).getString() + (changed ? " *" : "");
        g.text(font, GuiUtil.ellipsize(font, name, w - valueW - 14), x + 4, y + (h - 8) / 2, isSelected ? 0xFFFFFFFF : 0xFFD0D0D0);
        g.text(font, value, x + w - valueW - 6, y + (h - 8) / 2, changed ? 0xFF55FFFF : 0xFF909090);
        if (hovered) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(a.value().getDescriptionId()));
            lines.add(Component.literal(ItemData.holderId(a)).withStyle(ChatFormatting.DARK_GRAY));
            lines.add(Component.translatable("gui.playerattributes.value", format(inst.getValue())).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.playerattributes.basevalue", format(inst.getBaseValue())).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.attribute.default", format(a.value().getDefaultValue())).withStyle(ChatFormatting.GRAY));
            if (!inst.getModifiers().isEmpty()) {
                lines.add(Component.translatable("gui.playerattributes.modifiers", inst.getModifiers().size()).withStyle(ChatFormatting.GRAY));
            }
            if (!a.value().isClientSyncable()) {
                lines.add(Component.translatable("gui.playerattributes.notsynced").withStyle(ChatFormatting.GOLD));
            }
            g.setComponentTooltipForNextFrame(font, lines, mx, my);
        }
    }

    private void renderModifier(GuiGraphicsExtractor g, AttributeModifier m, int index, int x, int y, int w, int h, boolean hovered, int mx, int my) {
        if (hovered) g.fill(x, y, x + w, y + h, 0x30FF4040);
        String amount = format(m.amount());
        String op = switch (m.operation()) {
            case ADD_VALUE -> (m.amount() >= 0 ? "+" : "") + amount;
            case ADD_MULTIPLIED_BASE -> (m.amount() >= 0 ? "+" : "") + amount + "x base";
            case ADD_MULTIPLIED_TOTAL -> "x" + amount + " total";
        };
        int opW = font.width(op);
        g.text(font, GuiUtil.ellipsize(font, m.id().toString(), w - opW - 24), x + 4, y + (h - 8) / 2, 0xFFD0D0D0);
        g.text(font, op, x + w - opW - 18, y + (h - 8) / 2, m.amount() >= 0 ? 0xFF5555FF : 0xFFFF5555);
        g.text(font, "✕", x + w - 12, y + (h - 8) / 2, hovered ? 0xFFFF5555 : 0xFF707070);
        if (hovered) g.setTooltipForNextFrame(font, Component.translatable("gui.playerattributes.removemodifier"), mx, my);
    }

    @Override
    public void tick() {
        super.tick();
        // The server's answers arrive as attribute updates: keep the modifier list current.
        if (modifiers != null && selected != null) {
            AttributeInstance inst = instance(selected);
            if (inst != null) {
                List<AttributeModifier> now = new ArrayList<>(inst.getModifiers());
                if (!now.equals(modifiers.entries())) modifiers.setEntries(now);
            }
        }
    }

    @Override
    protected void extractContentAbove(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        var style = StyleManager.get();
        boolean ok = allowed();
        g.centeredText(font, Component.translatable(ok ? "gui.playerattributes.allowed" : "gui.playerattributes.denied"),
                width / 2, 20, ok ? style.okColor() : style.errorColor());
        Holder<Attribute> a = selected;
        AttributeInstance inst = a == null ? null : instance(a);
        if (a == null || inst == null) {
            g.text(font, Component.translatable("gui.playerattributes.pick"), panelX, panelY + 4, style.mutedColor());
            return;
        }
        g.text(font, Component.translatable(a.value().getDescriptionId()), panelX, panelY + 2, 0xFFFFFFFF);
        String range = a.value() instanceof RangedAttribute r ? "  [" + format(r.getMinValue()) + " – " + format(r.getMaxValue()) + "]" : "";
        g.text(font, ItemData.holderId(a) + range, panelX, panelY + 13, 0xFF707070);
        g.text(font, Component.translatable("gui.playerattributes.value", format(inst.getValue())), panelX, panelY + 26, 0xFF55FFFF);
        if (modifiers != null) {
            g.text(font, Component.translatable("gui.playerattributes.modifiers", inst.getModifiers().size()), panelX, modifiers.getY() - 10, style.mutedColor());
        }
    }
}
