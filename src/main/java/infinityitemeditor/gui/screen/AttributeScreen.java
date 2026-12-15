package infinityitemeditor.gui.screen;

import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.widget.StyledCycle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Attribute modifiers: any attribute, any amount, operation and slot, on any item. */
public class AttributeScreen extends PickerScreen<Holder<Attribute>, ItemAttributeModifiers.Entry> {
    private static String amountText = "1";
    /** Optional modifier id; blank gives a random one. */
    private static String idText = "";
    private static AttributeModifier.Operation operation = AttributeModifier.Operation.ADD_VALUE;
    private static EquipmentSlotGroup slot = EquipmentSlotGroup.ANY;
    /** Whether new modifiers show their line in the tooltip. */
    private static boolean hiddenInTooltip = false;

    public AttributeScreen(Screen parent, EditSession session) {
        super(Component.translatable("gui.attributewheel"), parent, session);
    }

    /** True when players have this attribute, so a modifier on it changes the player. */
    private static boolean affectsPlayer(Holder<Attribute> attribute) {
        return net.minecraft.world.entity.ai.attributes.DefaultAttributes.getSupplier(net.minecraft.world.entity.EntityTypes.PLAYER).hasAttribute(attribute);
    }

    private static ItemAttributeModifiers.Display display() {
        return hiddenInTooltip ? ItemAttributeModifiers.Display.hidden() : ItemAttributeModifiers.Display.attributeModifiers();
    }

    private ItemAttributeModifiers current() {
        return stack().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
    }

    @Override
    protected List<Holder<Attribute>> all() {
        return ItemData.holders(Registries.ATTRIBUTE);
    }

    @Override
    protected String searchText(Holder<Attribute> entry) {
        return Component.translatable(entry.value().getDescriptionId()).getString() + " " + ItemData.holderId(entry);
    }

    @Override
    protected Component label(Holder<Attribute> entry) {
        return Component.translatable(entry.value().getDescriptionId());
    }

    @Override
    protected List<Component> tooltip(Holder<Attribute> entry) {
        List<Component> lines = new ArrayList<>();
        String id = ItemData.holderId(entry);
        lines.add(Component.translatable(entry.value().getDescriptionId()));
        lines.add(Component.literal(id).withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("gui.attribute.namespace", id.contains(":") ? id.substring(0, id.indexOf(':')) : "minecraft").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.attribute.default", ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(entry.value().getDefaultValue())).withStyle(ChatFormatting.GRAY));
        if (entry.value() instanceof net.minecraft.world.entity.ai.attributes.RangedAttribute ranged) {
            lines.add(Component.translatable("gui.attribute.range",
                    ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(ranged.getMinValue()),
                    ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(ranged.getMaxValue())).withStyle(ChatFormatting.GRAY));
        }
        lines.add(affectsPlayer(entry)
                ? Component.translatable("gui.attribute.player.yes").withStyle(ChatFormatting.GREEN)
                : Component.translatable("gui.attribute.player.no").withStyle(ChatFormatting.GOLD));
        return lines;
    }

    @Override
    protected List<Component> appliedTooltip(ItemAttributeModifiers.Entry entry) {
        List<Component> lines = new ArrayList<>(tooltip(entry.attribute()));
        AttributeModifier m = entry.modifier();
        lines.add(Component.translatable("gui.attribute.modifierid", m.id().toString()).withStyle(ChatFormatting.DARK_AQUA));
        lines.add(Component.translatable("enum.equipmentslottype._", entry.slot().getSerializedName()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("enum.operation._", m.operation().getSerializedName()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("attribute.amount._", m.amount() >= Double.MAX_VALUE ? "∞" : Double.toString(m.amount())).withStyle(ChatFormatting.GRAY));
        return lines;
    }

    @Override
    protected List<Filter<Holder<Attribute>>> filters() {
        return List.of(
                new Filter<>(Component.translatable("filter.all"), a -> true),
                new Filter<>(Component.translatable("filter.player"), AttributeScreen::affectsPlayer),
                new Filter<>(Component.translatable("filter.mobonly"), a -> !affectsPlayer(a)),
                new Filter<>(Component.translatable("filter.minecraft"), a -> ItemData.holderId(a).startsWith("minecraft:")),
                new Filter<>(Component.translatable("filter.modded"), a -> !ItemData.holderId(a).startsWith("minecraft:")));
    }

    @Override
    protected boolean editsInPlace() {
        return true;
    }

    /** Gives the applied modifier the amount, operation and slot above, keeping its id. */
    @Override
    protected void onAppliedClicked(ItemAttributeModifiers.Entry entry) {
        Double amount = parseAmount();
        if (amount == null) return;
        List<ItemAttributeModifiers.Entry> list = new ArrayList<>(current().modifiers());
        int index = list.indexOf(entry);
        if (index < 0) return;
        list.set(index, new ItemAttributeModifiers.Entry(entry.attribute(), new AttributeModifier(entry.modifier().id(), amount, operation), slot, display()));
        setComponent(DataComponents.ATTRIBUTE_MODIFIERS, new ItemAttributeModifiers(list));
    }

    /** The amount field: a number, or inf / infinity / ∞ (with an optional minus) for the largest value. */
    private Double parseAmount() {
        String text = amountText.trim().toLowerCase(Locale.ROOT);
        boolean negative = text.startsWith("-");
        String bare = negative || text.startsWith("+") ? text.substring(1) : text;
        if (bare.equals("inf") || bare.equals("infinity") || bare.equals("∞")) {
            return negative ? -Double.MAX_VALUE : Double.MAX_VALUE;
        }
        double amount;
        try {
            amount = Double.parseDouble(text);
        } catch (NumberFormatException e) {
            showError("Amount is not a number: " + amountText);
            return null;
        }
        if (Double.isNaN(amount) || Double.isInfinite(amount)) {
            showError("Amount must be a finite number");
            return null;
        }
        return amount;
    }

    @Override
    protected List<ItemAttributeModifiers.Entry> applied() {
        return new ArrayList<>(current().modifiers());
    }

    @Override
    protected Component appliedLabel(ItemAttributeModifiers.Entry entry) {
        AttributeModifier m = entry.modifier();
        String amount = ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(m.amount());
        String op = switch (m.operation()) {
            case ADD_VALUE -> (m.amount() >= 0 ? "+" : "") + amount;
            case ADD_MULTIPLIED_BASE -> (m.amount() >= 0 ? "+" : "") + amount + "x base";
            case ADD_MULTIPLIED_TOTAL -> "x" + amount + " total";
        };
        return Component.empty()
                .append(Component.translatable(entry.attribute().value().getDescriptionId()))
                .append(Component.literal(" " + op).withStyle(m.amount() >= 0 ? ChatFormatting.BLUE : ChatFormatting.RED))
                .append(Component.literal(" (" + entry.slot().getSerializedName() + ")").withStyle(ChatFormatting.GRAY));
    }

    @Override
    protected void addEntry(Holder<Attribute> entry) {
        Double amount = parseAmount();
        if (amount == null) return;
        Identifier id;
        if (!idText.isBlank()) {
            id = Identifier.tryParse(idText.trim());
            if (id == null) {
                showError("Invalid modifier id: " + idText);
                return;
            }
            // Ids must be unique per attribute: the same id twice would replace, not add.
            Identifier chosen = id;
            if (current().modifiers().stream().anyMatch(m -> m.attribute().equals(entry) && m.modifier().id().equals(chosen))) {
                showError("This attribute already has a modifier with id " + chosen);
                return;
            }
        } else {
            String path = entry.unwrapKey().map(k -> k.identifier().getPath()).orElse("attribute").replace('/', '_');
            id = Identifier.fromNamespaceAndPath(InfinityItemEditor.MODID, path + "_" + UUID.randomUUID().toString().substring(0, 8));
        }
        List<ItemAttributeModifiers.Entry> list = new ArrayList<>(current().modifiers());
        list.add(new ItemAttributeModifiers.Entry(entry, new AttributeModifier(id, amount, operation), slot, display()));
        setComponent(DataComponents.ATTRIBUTE_MODIFIERS, new ItemAttributeModifiers(list));
    }

    @Override
    protected void removeEntry(ItemAttributeModifiers.Entry entry) {
        List<ItemAttributeModifiers.Entry> list = new ArrayList<>(current().modifiers());
        list.remove(entry);
        setComponent(DataComponents.ATTRIBUTE_MODIFIERS, new ItemAttributeModifiers(list));
    }

    @Override
    protected void clearAll() {
        setComponent(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
    }

    @Override
    protected int addSettings(int x, int y, int w) {
        int third = (w - 8) / 3;
        EditBox amount = add(new EditBox(font, x, y + 1, third - 46, 18, Component.translatable("attribute.amount._", "")));
        amount.setValue(amountText);
        amount.setHint(Component.literal("Amount").withStyle(ChatFormatting.DARK_GRAY));
        amount.setResponder(v -> {
            amountText = v;
            String t = v.trim().toLowerCase(Locale.ROOT).replaceFirst("^[-+]", "");
            boolean ok = t.equals("inf") || t.equals("infinity") || t.equals("∞");
            if (!ok) {
                try {
                    ok = Double.isFinite(Double.parseDouble(v.trim()));
                } catch (NumberFormatException e) {
                    ok = false;
                }
            }
            amount.setTextColor(ok ? 0xFFE0E0E0 : 0xFFFF5555);
        });
        // The 1.16 "Infinity" amount: the largest number an attribute modifier can hold.
        add(infinityitemeditor.gui.widget.StyledButton.of(x + third - 44, y, 44, 20, Component.translatable("gui.attributewheel.infinity"),
                () -> amount.setValue(amountText.trim().startsWith("-") ? "-infinity" : "infinity")));
        add(new infinityitemeditor.gui.widget.StyledToggle(x + 2 * third + 8, y + 22, third, 20, Component.translatable("gui.attribute.hidden"),
                hiddenInTooltip, v -> hiddenInTooltip = v)).tooltip(Component.translatable("gui.attribute.hidden.tooltip"));
        EditBox idBox = add(new EditBox(font, x, y + 23, 2 * third + 4, 18, Component.translatable("gui.attribute.id")));
        idBox.setMaxLength(256);
        idBox.setValue(idText);
        idBox.setHint(Component.translatable("gui.attribute.id.hint").withStyle(ChatFormatting.DARK_GRAY));
        idBox.setResponder(v -> {
            idText = v;
            idBox.setTextColor(v.isBlank() || Identifier.tryParse(v.trim()) != null ? 0xFFE0E0E0 : 0xFFFF5555);
        });
        add(new StyledCycle<>(x + third + 4, y, third, 20, Component.translatable("gui.attribute.operation"), List.of(AttributeModifier.Operation.values()), operation,
                o -> Component.literal(o.getSerializedName().toLowerCase(Locale.ROOT)), o -> operation = o));
        add(new StyledCycle<>(x + 2 * third + 8, y, third, 20, Component.translatable("gui.attribute.slot"), List.of(EquipmentSlotGroup.values()), slot,
                s -> Component.literal(s.getSerializedName()), s -> slot = s));
        return 42;
    }
}
