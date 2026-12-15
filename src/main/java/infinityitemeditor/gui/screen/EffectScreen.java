package infinityitemeditor.gui.screen;

import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.widget.NumberSlider;
import infinityitemeditor.gui.widget.StyledCycle;
import infinityitemeditor.gui.widget.StyledToggle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.SuspiciousStewEffects;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Potion effects (potion_contents: base potion and custom effects) or suspicious stew effects.
 * Works on any item; drinkable effects only apply to items that can be consumed.
 */
public class EffectScreen extends PickerScreen<Holder<MobEffect>, Object> {
    /** The 1.16 editor allowed durations up to this many ticks. */
    private static final int MAX_TICKS = 9_999_999;
    /** Duration in ticks; the slider sets whole seconds, the field any tick count. */
    private static int ticks = 60 * 20;
    private static boolean infinite;
    private static int amplifier;
    private static boolean ambient;
    private static boolean particles = true;
    private static boolean showIcon = true;
    private net.minecraft.client.gui.components.EditBox ticksBox;
    private final boolean stew;
    /** Effects of the mob the item spawns (entity_data active_effects) instead of the item's own. */
    private final boolean entity;

    public EffectScreen(Screen parent, EditSession session, boolean stew) {
        this(parent, session, stew, false);
    }

    private EffectScreen(Screen parent, EditSession session, boolean stew, boolean entity) {
        super(Component.translatable(entity ? "gui.entityeffects" : stew ? "gui.stew" : "gui.potioneffectwheel"), parent, session);
        this.stew = stew;
        this.entity = entity;
    }

    /** Edits the active effects of the entity a spawn egg (or any item with entity_data) spawns. */
    public static EffectScreen forEntity(Screen parent, EditSession session) {
        return new EffectScreen(parent, session, false, true);
    }

    private static final com.mojang.serialization.Codec<List<MobEffectInstance>> EFFECTS = MobEffectInstance.CODEC.listOf();

    private List<MobEffectInstance> entityEffects() {
        net.minecraft.nbt.Tag tag = ItemData.entityTag(stack()).get("active_effects");
        if (tag == null) return new ArrayList<>();
        return new ArrayList<>(EFFECTS.parse(ItemData.ops(), tag).result().orElse(List.of()));
    }

    private void setEntityEffects(List<MobEffectInstance> effects) {
        net.minecraft.nbt.CompoundTag tag = ItemData.entityTag(stack());
        if (effects.isEmpty()) {
            tag.remove("active_effects");
        } else {
            var encoded = EFFECTS.encodeStart(ItemData.ops(), effects);
            if (encoded.result().isEmpty()) {
                showError(encoded.error().map(e -> e.message()).orElse("Invalid effect"));
                return;
            }
            tag.put("active_effects", encoded.result().get());
        }
        apply(ItemData.withEntityData(stack(), ItemData.entityType(stack(), net.minecraft.world.entity.EntityTypes.PIG), tag));
    }

    private PotionContents potion() {
        return stack().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
    }

    private SuspiciousStewEffects stewEffects() {
        return stack().getOrDefault(DataComponents.SUSPICIOUS_STEW_EFFECTS, SuspiciousStewEffects.EMPTY);
    }

    private int durationTicks() {
        return infinite ? MobEffectInstance.INFINITE_DURATION : Math.max(1, Math.min(MAX_TICKS, ticks));
    }

    @Override
    protected List<Holder<MobEffect>> all() {
        return ItemData.holders(Registries.MOB_EFFECT);
    }

    @Override
    protected String searchText(Holder<MobEffect> entry) {
        return entry.value().getDisplayName().getString() + " " + ItemData.holderId(entry);
    }

    @Override
    protected Component label(Holder<MobEffect> entry) {
        ChatFormatting color = switch (entry.value().getCategory()) {
            case BENEFICIAL -> ChatFormatting.BLUE;
            case HARMFUL -> ChatFormatting.RED;
            case NEUTRAL -> ChatFormatting.GRAY;
        };
        return entry.value().getDisplayName().copy().withStyle(color);
    }

    @Override
    protected ItemStack icon(Holder<MobEffect> entry) {
        ItemStack potion = new ItemStack(Items.POTION);
        potion.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(entry.value().getColor()), List.of(), Optional.empty()));
        return potion;
    }

    @Override
    protected List<Component> tooltip(Holder<MobEffect> entry) {
        return tooltip(entry, amplifier);
    }

    /** Name, id, category and, as the 1.16 tooltip showed, the attribute modifiers "When Applied". */
    private List<Component> tooltip(Holder<MobEffect> entry, int amp) {
        List<Component> lines = new ArrayList<>();
        MobEffect effect = entry.value();
        lines.add(effect.getDisplayName());
        lines.add(Component.literal(ItemData.holderId(entry)).withStyle(ChatFormatting.DARK_GRAY));
        String category = switch (effect.getCategory()) {
            case BENEFICIAL -> "filter.effect.beneficial";
            case HARMFUL -> "filter.effect.harmful";
            case NEUTRAL -> "filter.effect.neutral";
        };
        lines.add(Component.translatable(category).withStyle(effect.getCategory().getTooltipFormatting()));
        lines.add(Component.translatable("gui.effect.color", String.format("#%06X", effect.getColor() & 0xFFFFFF)).withStyle(ChatFormatting.GRAY));
        if (effect.isInstantaneous()) lines.add(Component.translatable("gui.effect.instant").withStyle(ChatFormatting.GRAY));
        List<Component> modifiers = new ArrayList<>();
        effect.createModifiers(amp, (attribute, modifier) -> {
            double amount = modifier.amount();
            double shown = modifier.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE ? amount : amount * 100;
            String suffix = modifier.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE ? "" : "%";
            String text = (amount >= 0 ? "+" : "") + net.minecraft.world.item.component.ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(shown) + suffix + " ";
            modifiers.add(Component.literal(text).append(Component.translatable(attribute.value().getDescriptionId()))
                    .withStyle(amount >= 0 ? ChatFormatting.BLUE : ChatFormatting.RED));
        });
        if (!modifiers.isEmpty()) {
            lines.add(Component.translatable("potion.whenDrank").withStyle(ChatFormatting.DARK_PURPLE));
            lines.addAll(modifiers);
        }
        return lines;
    }

    @Override
    protected List<Component> appliedTooltip(Object entry) {
        if (entry instanceof MobEffectInstance e) {
            List<Component> lines = tooltip(e.getEffect(), e.getAmplifier());
            lines.add(Component.translatable("gui.effect.ticks", e.isInfiniteDuration() ? "∞" : Integer.toString(e.getDuration())).withStyle(ChatFormatting.GRAY));
            return lines;
        }
        if (entry instanceof SuspiciousStewEffects.Entry e) {
            List<Component> lines = tooltip(e.effect(), 0);
            lines.add(Component.translatable("gui.effect.ticks", Integer.toString(e.duration())).withStyle(ChatFormatting.GRAY));
            return lines;
        }
        return List.of();
    }

    @Override
    protected boolean editsInPlace() {
        return true;
    }

    /** Gives the applied effect the duration, amplifier and flags above. */
    @Override
    protected void onAppliedClicked(Object entry) {
        Holder<MobEffect> effect = entry instanceof MobEffectInstance e ? e.getEffect()
                : entry instanceof SuspiciousStewEffects.Entry e ? e.effect() : null;
        if (effect == null) return;
        removeEntry(entry);
        addEntry(effect);
    }

    @Override
    protected List<Filter<Holder<MobEffect>>> filters() {
        return List.of(
                new Filter<>(Component.translatable("filter.all"), e -> true),
                new Filter<>(Component.translatable("filter.effect.beneficial"), e -> e.value().getCategory() == MobEffectCategory.BENEFICIAL),
                new Filter<>(Component.translatable("filter.effect.harmful"), e -> e.value().getCategory() == MobEffectCategory.HARMFUL),
                new Filter<>(Component.translatable("filter.effect.neutral"), e -> e.value().getCategory() == MobEffectCategory.NEUTRAL),
                new Filter<>(Component.translatable("filter.minecraft"), e -> ItemData.holderId(e).startsWith("minecraft:")),
                new Filter<>(Component.translatable("filter.modded"), e -> !ItemData.holderId(e).startsWith("minecraft:")));
    }

    @Override
    protected List<Object> applied() {
        if (entity) return new ArrayList<>(entityEffects());
        return stew ? new ArrayList<>(stewEffects().effects()) : new ArrayList<>(potion().customEffects());
    }

    @Override
    protected Component appliedLabel(Object entry) {
        if (entry instanceof MobEffectInstance e) {
            Component name = PotionContents.getPotionDescription(e.getEffect(), e.getAmplifier());
            String time = e.isInfiniteDuration() ? "∞" : formatTicks(e.getDuration());
            return Component.empty().append(name).append(Component.literal(" " + time).withStyle(ChatFormatting.GRAY));
        }
        if (entry instanceof SuspiciousStewEffects.Entry e) {
            return Component.empty().append(e.effect().value().getDisplayName()).append(Component.literal(" " + formatTicks(e.duration())).withStyle(ChatFormatting.GRAY));
        }
        return Component.literal(String.valueOf(entry));
    }

    private static String formatTicks(int ticks) {
        int s = ticks / 20;
        return String.format("%d:%02d", s / 60, s % 60);
    }

    @Override
    protected void addEntry(Holder<MobEffect> entry) {
        if (entity) {
            List<MobEffectInstance> list = entityEffects();
            list.removeIf(e -> e.is(entry));
            list.add(new MobEffectInstance(entry, durationTicks(), amplifier, ambient, particles, showIcon));
            setEntityEffects(list);
        } else if (stew) {
            setComponent(DataComponents.SUSPICIOUS_STEW_EFFECTS, stewEffects().withEffectAdded(new SuspiciousStewEffects.Entry(entry, durationTicks())));
        } else {
            MobEffectInstance instance = new MobEffectInstance(entry, durationTicks(), amplifier, ambient, particles, showIcon);
            setComponent(DataComponents.POTION_CONTENTS, potion().withEffectAdded(instance));
        }
    }

    @Override
    protected void removeEntry(Object entry) {
        if (entity) {
            List<MobEffectInstance> list = entityEffects();
            list.remove(entry);
            setEntityEffects(list);
        } else if (stew) {
            List<SuspiciousStewEffects.Entry> list = new ArrayList<>(stewEffects().effects());
            list.remove(entry);
            setComponent(DataComponents.SUSPICIOUS_STEW_EFFECTS, new SuspiciousStewEffects(list));
        } else {
            PotionContents p = potion();
            List<MobEffectInstance> list = new ArrayList<>(p.customEffects());
            list.remove(entry);
            setComponent(DataComponents.POTION_CONTENTS, new PotionContents(p.potion(), p.customColor(), list, p.customName()));
        }
    }

    @Override
    protected void clearAll() {
        if (entity) {
            setEntityEffects(List.of());
        } else if (stew) {
            setComponent(DataComponents.SUSPICIOUS_STEW_EFFECTS, SuspiciousStewEffects.EMPTY);
        } else {
            PotionContents p = potion();
            setComponent(DataComponents.POTION_CONTENTS, new PotionContents(p.potion(), p.customColor(), List.of(), p.customName()));
        }
    }

    @Override
    protected int addSettings(int x, int y, int w) {
        int third = (w - 8) / 3;
        NumberSlider duration = add(NumberSlider.ofInt(x, y, third, 20, Component.translatable("gui.effect.duration"), 1, 3600, Math.max(1, ticks / 20), v -> {
            ticks = v * 20;
            if (ticksBox != null && !ticksBox.isFocused()) ticksBox.setValue(Integer.toString(ticks));
        }).format(v -> formatTicks((int) v * 20)));
        duration.active = !infinite;
        // Exact ticks, up to 9,999,999 (about 5.8 days), as the 1.16 duration field.
        int boxW = third / 2 - 2;
        ticksBox = add(new net.minecraft.client.gui.components.EditBox(font, x + third + 4, y + 1, boxW, 18, Component.translatable("gui.effect.tickfield")));
        ticksBox.setMaxLength(7);
        ticksBox.setValue(Integer.toString(ticks));
        ticksBox.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("gui.effect.tickfield")));
        net.minecraft.client.gui.components.EditBox field = ticksBox;
        ticksBox.setResponder(v -> {
            boolean ok = v.matches("[0-9]{1,7}");
            field.setTextColor(ok ? 0xFFE0E0E0 : 0xFFFF5555);
            if (!ok) return;
            ticks = Math.max(1, Math.min(MAX_TICKS, Integer.parseInt(v)));
            duration.setNumber(ticks / 20.0);
        });
        ticksBox.active = !infinite;
        net.minecraft.client.gui.components.EditBox box = ticksBox;
        add(new StyledToggle(x + third + 6 + boxW, y, third - boxW - 2, 20, Component.translatable("gui.attributewheel.infinity"), infinite, v -> {
            infinite = v;
            duration.active = !v;
            box.active = !v;
        }));
        if (stew) {
            return 20;
        }
        add(NumberSlider.ofInt(x + 2 * third + 8, y, third, 20, Component.translatable("gui.effect.amplifier"), 0, 255, amplifier, v -> amplifier = v)
                .format(v -> Integer.toString((int) v + 1)));
        int y2 = y + 22;
        add(new StyledToggle(x, y2, third, 20, Component.translatable("gui.effectwheel.ambient"), ambient, v -> ambient = v));
        add(new StyledToggle(x + third + 4, y2, third, 20, Component.translatable("gui.effectwheel.showparticles"), particles, v -> particles = v));
        add(new StyledToggle(x + 2 * third + 8, y2, third, 20, Component.translatable("gui.effectwheel.showicon"), showIcon, v -> showIcon = v));
        if (entity) {
            return 42;
        }
        int y3 = y2 + 22;
        List<Optional<Holder<Potion>>> potions = new ArrayList<>();
        potions.add(Optional.empty());
        for (Holder<Potion> p : ItemData.<Potion>holders(Registries.POTION)) potions.add(Optional.of(p));
        add(new StyledCycle<>(x, y3, third * 2 + 4, 20, Component.translatable("gui.potion.base"), potions, potion().potion(),
                p -> p.map(h -> Component.literal(ItemData.holderId(h))).orElse(Component.translatable("gui.main.none")), p -> {
            PotionContents c = potion();
            setComponent(DataComponents.POTION_CONTENTS, new PotionContents(p, c.customColor(), c.customEffects(), c.customName()));
        }));
        add(infinityitemeditor.gui.widget.StyledButton.of(x + third * 2 + 8, y3, third, 20, Component.translatable("gui.potion.color"), () -> open(new ColorScreen(this, session))));
        if (!stack().has(DataComponents.CONSUMABLE)) {
            // Effects only apply when the item is consumed: let any item be drunk.
            add(infinityitemeditor.gui.widget.StyledButton.of(x, y3 + 22, third * 2 + 4, 20, Component.translatable("gui.potion.makedrinkable"), () -> {
                if (apply(ItemData.withComponentSnbt(stack(), DataComponents.CONSUMABLE, "{animation:\"drink\",sound:\"minecraft:entity.generic.drink\"}"))) {
                    rebuildWidgets();
                }
            }));
            return 86;
        }
        return 64;
    }
}
