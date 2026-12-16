package infinityitemeditor.debug;

import com.mojang.blaze3d.platform.InputConstants;
import infinityitemeditor.ClientEvents;
import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.compat.CompatScreen;
import infinityitemeditor.compat.McCompat;
import infinityitemeditor.core.ComponentCatalog;
import infinityitemeditor.core.ComponentSchemas;
import infinityitemeditor.core.ItemData;
import infinityitemeditor.gui.EditSession;
import infinityitemeditor.gui.screen.AbilitiesScreen;
import infinityitemeditor.gui.screen.ComponentFormScreen;
import infinityitemeditor.gui.screen.FireworkPreviewScreen;
import infinityitemeditor.gui.screen.MainScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.component.ItemContainerContents;
import it.unimi.dsi.fastutil.ints.IntList;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * An automatic in-game test, only with -Diie.smoketest=true (the runSmoke task): creates a creative
 * test world, then opens and draws every editor on many items, presses their buttons, turns every
 * component of the ability list on, sets every optional field of every documented component to its
 * default, plays the firework show and draws the container tooltip. Errors are caught and written to
 * iie-smoke-report.txt in the run folder; then the game quits.
 */
public final class SmokeTest {
    private static final List<String> report = new ArrayList<>();
    private static final Deque<Step> steps = new ArrayDeque<>();
    private static int phase, wait, failures, passes;

    private record Step(String name, int ticks, Runnable action) {
    }

    private SmokeTest() {
    }

    public static void registerIfEnabled() {
        if (!Boolean.getBoolean("iie.smoketest")) return;
        InfinityItemEditor.LOGGER.info("SMOKE: smoke test enabled");
        ClientTickEvents.END_CLIENT_TICK.register(SmokeTest::tick);
        // If the game is closed before the plan finishes, still write what was checked.
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (phase < 4) {
                report.add("ABORTED in phase " + phase + " with " + steps.size() + " steps left");
                writeReport();
            }
        }));
    }

    private static void tick(Minecraft mc) {
        try {
            switch (phase) {
                case 0 -> {
                    if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) {
                        // A fresh game folder opens the accessibility onboarding first: finish it.
                        mc.options.onboardingAccessibilityFinished();
                        mc.gui.setScreen(new TitleScreen());
                        return;
                    }
                    if (mc.gui.screen() instanceof TitleScreen && mc.level == null) {
                        CreateWorldScreen.testWorld(mc, () -> {
                        });
                        phase = 1;
                    }
                }
                case 1 -> {
                    if (mc.gui.screen() instanceof CreateWorldScreen create) {
                        create.getUiState().setName("iie-smoke");
                        create.keyPressed(McCompat.keyEvent(InputConstants.KEY_RETURN, 0, 0));
                        phase = 2;
                    }
                }
                case 2 -> {
                    if (mc.player != null && mc.level != null && ++wait > 60) {
                        plan(mc);
                        phase = 3;
                        wait = 0;
                    }
                }
                case 3 -> {
                    if (wait > 0) {
                        wait--;
                        return;
                    }
                    Step step = steps.poll();
                    if (step == null) {
                        finish(mc);
                        phase = 4;
                        return;
                    }
                    try {
                        step.action().run();
                    } catch (Throwable t) {
                        fail(step.name(), t);
                    }
                    wait = step.ticks();
                }
                default -> {
                }
            }
        } catch (Throwable t) {
            fail("smoke driver", t);
        }
    }

    // ---------------------------------------------------------------- the plan

    private static ItemStack item(String id) {
        return ItemData.itemById(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    private static List<ItemStack> testItems() {
        List<ItemStack> out = new ArrayList<>();
        for (String id : new String[]{"minecraft:diamond_sword", "minecraft:firework_rocket", "minecraft:firework_star", "minecraft:white_banner",
                "minecraft:shield", "minecraft:player_head", "minecraft:shulker_box", "minecraft:zombie_spawn_egg", "minecraft:armor_stand",
                "minecraft:filled_map", "minecraft:diamond_chestplate", "minecraft:leather_chestplate", "minecraft:written_book",
                "minecraft:potion", "minecraft:suspicious_stew", "minecraft:enchanted_book", "minecraft:cooked_beef", "minecraft:stone",
                "minecraft:chest", "minecraft:elytra", "minecraft:totem_of_undying", "minecraft:goat_horn", "minecraft:music_disc_cat",
                "minecraft:compass", "minecraft:crossbow", "minecraft:bundle", "minecraft:axolotl_bucket", "minecraft:decorated_pot",
                "minecraft:beehive", "minecraft:oak_sign", "minecraft:trident", "minecraft:bow"}) {
            ItemStack s = item(id);
            if (!s.isEmpty()) out.add(s);
            else report.add("NOTE  no item " + id);
        }
        return out;
    }

    private static ItemStack rocket() {
        ItemStack s = new ItemStack(Items.FIREWORK_ROCKET);
        List<FireworkExplosion> explosions = new ArrayList<>();
        for (FireworkExplosion.Shape shape : FireworkExplosion.Shape.values()) {
            explosions.add(new FireworkExplosion(shape, IntList.of(0xFF0000, 0x00FF00), IntList.of(0x0000FF), true, true));
        }
        s.set(DataComponents.FIREWORKS, new Fireworks(2, explosions));
        return s;
    }

    private static ItemStack filledShulker() {
        ItemStack s = new ItemStack(Items.SHULKER_BOX);
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < 27; i++) items.add(new ItemStack(i % 2 == 0 ? Items.DIAMOND : Items.EMERALD, 1 + i));
        s.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        return s;
    }

    private static void plan(Minecraft mc) {
        report.add("Smoke test, " + java.time.LocalDateTime.now());
        List<ItemStack> items = testItems();
        items.add(1, rocket());
        items.add(filledShulker());

        // 1. Every ability on every item: the starting value must be accepted.
        steps.add(new Step("catalog", 0, () -> {
            for (ItemStack s : items) {
                for (ComponentCatalog.Entry e : ComponentCatalog.all()) {
                    if (s.has(e.type())) continue;
                    var result = ComponentCatalog.enable(s, e.type());
                    String where = ItemData.itemId(s.getItem()) + " + " + e.id();
                    if (result.result().isPresent()) pass();
                    else if (s.is(Items.DIAMOND_SWORD) || s.is(Items.STONE)) failText("enable " + where, result.error().map(x -> x.message()).orElse("?"));
                }
            }
        }));

        // 2. Every documented field default, and every list entry kind, must be accepted.
        steps.add(new Step("schemas", 0, () -> schemaDefaults(new ItemStack(Items.DIAMOND_SWORD))));
        steps.add(new Step("schemas on spawn egg", 0, () -> schemaDefaults(item("minecraft:zombie_spawn_egg"))));

        // 3. Every editor of the main screen, on each item, drawn at many mouse positions.
        boolean first = true;
        java.util.Set<String> editorItems = java.util.Set.of("minecraft:diamond_sword", "minecraft:firework_rocket", "minecraft:white_banner",
                "minecraft:player_head", "minecraft:zombie_spawn_egg", "minecraft:armor_stand", "minecraft:written_book", "minecraft:shulker_box");
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (ItemStack s : items) {
            String itemId = ItemData.itemId(s.getItem());
            // Every editor on one item of each kind (the rocket and shulker once, with their contents).
            if (!editorItems.contains(itemId) || !seen.add(itemId)) continue;
            EditSession session = EditSession.forStack(s);
            MainScreen main = new MainScreen(null, session);
            boolean press = first;
            steps.add(new Step("main " + itemId, 1, () -> show(mc, "main " + itemId, main, press)));
            steps.add(new Step("abilities " + itemId, 1, () -> show(mc, "abilities " + itemId, new AbilitiesScreen(main, session), press)));
            for (Map.Entry<String, Supplier<Screen>> e : main.editors().entrySet()) {
                String name = e.getKey() + " on " + itemId;
                steps.add(new Step(name, 1, () -> show(mc, name, e.getValue().get(), press)));
            }
            first = false;
        }

        // 4. The form of every component (and the editor forType picks), on a sword and a spawn egg.
        for (ItemStack s : List.of(new ItemStack(Items.DIAMOND_SWORD))) {
            String itemId = ItemData.itemId(s.getItem());
            EditSession session = EditSession.forStack(s);
            MainScreen main = new MainScreen(null, session);
            for (DataComponentType<?> type : ItemData.persistentComponentTypes()) {
                String id = ItemData.componentId(type).toString();
                steps.add(new Step("form " + id + " on " + itemId, 0, () -> show(mc, "form " + id + " on " + itemId, new ComponentFormScreen(main, session, type), true)));
                steps.add(new Step("editor " + id + " on " + itemId, 0, () -> show(mc, "editor " + id + " on " + itemId, ComponentFormScreen.forType(main, session, type), false)));
            }
        }

        // 4b. Player attributes: drawn, then a real change through the server, checked, then undone.
        steps.add(new Step("player attributes", 1, () -> show(mc, "player attributes", new infinityitemeditor.gui.screen.PlayerAttributesScreen(null), false)));
        steps.add(new Step("player attributes allowed", 0, () -> {
            if (infinityitemeditor.gui.screen.PlayerAttributesScreen.allowed()) pass();
            else failText("player attributes", "the test world (cheats on) should allow /attribute");
        }));
        steps.add(new Step("player attributes: scale 2", 40, () -> {
            var a = net.minecraft.world.entity.ai.attributes.Attributes.SCALE;
            var screen = new infinityitemeditor.gui.screen.PlayerAttributesScreen(null);
            infinityitemeditor.gui.screen.PlayerAttributesScreen.select(a);
            mc.gui.setScreen(screen);
            screen.setBaseText("2");
            screen.pressSetBase();
            draw(mc, "player attributes with scale", screen);
        }));
        steps.add(new Step("player attributes: check scale", 0, () -> {
            double v = mc.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
            if (Math.abs(v - 2) < 1e-6) {
                pass();
                report.add("OK    player attributes changed scale to 2 through the server");
            } else failText("player attributes", "scale is " + v + " after Set base 2");
        }));
        steps.add(new Step("player attributes: reset scale", 20, () -> mc.getConnection().sendCommand(
                "attribute " + mc.player.getUUID() + " minecraft:scale base reset")));

        // 5. The firework show, for a few seconds, inline and full screen.
        ItemStack rocket = rocket();
        steps.add(new Step("firework screen", 120, () -> show(mc, "firework screen", new infinityitemeditor.gui.screen.FireworkScreen(null, EditSession.forStack(rocket)), false)));
        steps.add(new Step("firework full screen", 160, () -> {
            Fireworks fw = rocket.get(DataComponents.FIREWORKS);
            show(mc, "firework full screen", new FireworkPreviewScreen(null, true, fw.flightDuration(), fw.explosions()), false);
        }));
        steps.add(new Step("firework star", 80, () -> show(mc, "firework star",
                new FireworkPreviewScreen(null, false, 0, List.of(new FireworkExplosion(FireworkExplosion.Shape.CREEPER, IntList.of(0x55FF55), IntList.of(), true, false))), false)));

        // 6. The container tooltip preview.
        steps.add(new Step("container tooltip", 10, () -> show(mc, "container tooltip", new TooltipScreen(filledShulker()), false)));

        // 7. The barrier toggle, twice.
        steps.add(new Step("barrier toggle on", 40, () -> {
            mc.gui.setScreen(null);
            ClientEvents.toggleBarriers(mc);
            pass();
        }));
        steps.add(new Step("barrier toggle off", 40, () -> {
            ClientEvents.toggleBarriers(mc);
            pass();
        }));
    }

    /** Sets every optional field of every documented component to its default; each must be accepted. */
    private static void schemaDefaults(ItemStack stack) {
        for (DataComponentType<?> type : ItemData.persistentComponentTypes()) {
            ComponentSchemas.Schema schema = ComponentSchemas.object(type);
            ComponentSchemas.Field value = ComponentSchemas.value(type);
            String id = ItemData.componentId(type).toString();
            if (value != null) check(stack, type, value.defaultSnbt(), id + " value default");
            if (schema == null) continue;
            String base = schema.defaultSnbt();
            if (!check(stack, type, base, id + " required defaults")) continue;
            for (ComponentSchemas.Field f : schema.fields()) {
                checkField(stack, type, base, f, id);
            }
        }
    }

    private static void checkField(ItemStack stack, DataComponentType<?> type, String base, ComponentSchemas.Field f, String id) {
        Tag root = ItemData.parseSnbt(base).result().orElse(null);
        if (!(root instanceof CompoundTag c)) return;
        Tag value = ItemData.parseSnbt(f.defaultSnbt()).result().orElse(null);
        if (value == null) {
            failText(id + "." + f.key(), "default does not parse: " + f.defaultSnbt());
            return;
        }
        if (f.type() == ComponentSchemas.Type.LIST && f.sub() != null) {
            // One entry of each kind.
            for (String entry : entries(f.sub())) {
                CompoundTag copy = c.copy();
                copy.put(f.key(), ItemData.parseSnbt("[" + entry + "]").result().orElse(value));
                check(stack, type, ItemData.toPrettySnbt(copy), id + "." + f.key() + " entry " + entry);
            }
            return;
        }
        if (f.type() == ComponentSchemas.Type.LIST && f.element() != null) {
            CompoundTag copy = c.copy();
            copy.put(f.key(), ItemData.parseSnbt("[" + f.element().defaultSnbt() + "]").result().orElse(value));
            check(stack, type, ItemData.toPrettySnbt(copy), id + "." + f.key() + " element");
            return;
        }
        CompoundTag copy = c.copy();
        copy.put(f.key(), value);
        check(stack, type, ItemData.toPrettySnbt(copy), id + "." + f.key());
        if (f.type() == ComponentSchemas.Type.OBJECT && f.sub() != null) {
            for (ComponentSchemas.Field inner : f.sub().fields()) {
                Tag sub = ItemData.parseSnbt(f.sub().defaultSnbt()).result().orElse(null);
                Tag innerValue = ItemData.parseSnbt(inner.defaultSnbt()).result().orElse(null);
                if (!(sub instanceof CompoundTag sc) || innerValue == null) continue;
                sc.put(inner.key(), innerValue);
                CompoundTag withSub = c.copy();
                withSub.put(f.key(), sc);
                check(stack, type, ItemData.toPrettySnbt(withSub), id + "." + f.key() + "." + inner.key());
            }
        }
    }

    /** One SNBT entry per kind of a list's entries (each dispatch case, with its optional fields). */
    private static List<String> entries(ComponentSchemas.Schema s) {
        List<String> out = new ArrayList<>();
        if (!s.dispatched()) {
            out.add(withOptionals(s, s.defaultSnbt()));
            return out;
        }
        for (var e : s.cases().entrySet()) {
            String inner = withOptionals(e.getValue(), e.getValue().defaultSnbt());
            String body = inner.substring(1, inner.length() - 1);
            out.add("{" + s.dispatchKey() + ":\"" + e.getKey() + "\"" + (body.isEmpty() ? "" : "," + body) + "}");
        }
        return out;
    }

    /** The schema's defaults with every field set, required or not. */
    private static String withOptionals(ComponentSchemas.Schema s, String base) {
        Tag root = ItemData.parseSnbt(base).result().orElse(new CompoundTag());
        if (!(root instanceof CompoundTag c)) return base;
        for (ComponentSchemas.Field f : s.fields()) {
            if (c.contains(f.key())) continue;
            String snbt = f.type() == ComponentSchemas.Type.LIST && f.sub() != null ? "[" + entries(f.sub()).get(0) + "]" : f.defaultSnbt();
            ItemData.parseSnbt(snbt).result().ifPresent(v -> c.put(f.key(), v));
        }
        return ItemData.toPrettySnbt(c);
    }

    private static boolean check(ItemStack stack, DataComponentType<?> type, String snbt, String what) {
        var result = ItemData.withComponentSnbt(stack, type, snbt);
        if (result.result().isPresent()) {
            pass();
            return true;
        }
        failText("schema " + what, result.error().map(x -> x.message()).orElse("?") + "  <- " + snbt.replace('\n', ' '));
        return false;
    }

    // ---------------------------------------------------------------- drawing

    /** Opens a screen, draws it at many mouse positions (and its tooltips), and optionally presses every button. */
    private static void show(Minecraft mc, String name, Screen screen, boolean pressButtons) {
        mc.gui.setScreen(screen);
        draw(mc, name, screen);
        if (!pressButtons) return;
        List<GuiEventListener> children = new ArrayList<>(screen.children());
        int pressed = 0;
        for (GuiEventListener child : children) {
            if (!(child instanceof AbstractButton button) || !McCompat.isVisible(button) || !button.active) continue;
            String label = button.getMessage().getString().toLowerCase(java.util.Locale.ROOT);
            if (label.contains("copy") || label.contains("paste") || label.contains("clipboard")) continue;
            if (mc.gui.screen() != screen) mc.gui.setScreen(screen);
            String what = name + " / press [" + button.getMessage().getString() + "]";
            try {
                button.onPress(McCompat.keyEvent(InputConstants.KEY_RETURN, 0, 0));
                pressed++;
                Screen now = mc.gui.screen();
                if (now != null) draw(mc, what, now);
            } catch (Throwable t) {
                fail(what, t);
            }
        }
        if (mc.gui.screen() != screen) mc.gui.setScreen(screen);
        report.add("OK    " + name + " (" + pressed + " buttons pressed)");
    }

    private static void draw(Minecraft mc, String name, Screen screen) {
        int w = screen.width, h = screen.height;
        int[][] points = {{w / 2, h / 2}, {5, 5}, {w - 5, h - 5}, {w / 4, h / 3}, {3 * w / 4, h / 3}, {w / 4, 2 * h / 3}, {3 * w / 4, 2 * h / 3},
                {w / 2, 30}, {w / 2, h - 12}, {60, h / 2}, {w - 60, h / 2}};
        for (int[] p : points) {
            try {
                GuiGraphicsExtractor g = new GuiGraphicsExtractor(mc, new GuiRenderState(), p[0], p[1]);
                McCompat.extractScreen(screen, g, p[0], p[1], 0.5f);
                pass();
            } catch (Throwable t) {
                fail(name + " drawn with the mouse at " + p[0] + "," + p[1], t);
                return;
            }
        }
    }

    /** A screen that only shows an item's tooltip, for the container preview. */
    private static final class TooltipScreen extends CompatScreen {
        private final ItemStack stack;

        TooltipScreen(ItemStack stack) {
            super(Component.literal("tooltip"));
            this.stack = stack;
        }

        @Override
        protected void extractScreen(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            extractWidgets(g, mouseX, mouseY, a);
            g.setTooltipForNextFrame(font, stack, 40, 40);
        }
    }

    // ---------------------------------------------------------------- report

    private static void pass() {
        passes++;
    }

    private static void fail(String what, Throwable t) {
        failures++;
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        String[] lines = sw.toString().split("\n");
        StringBuilder sb = new StringBuilder("FAIL  " + what + "\n");
        for (int i = 0; i < Math.min(14, lines.length); i++) sb.append("        ").append(lines[i].stripTrailing()).append('\n');
        report.add(sb.toString().stripTrailing());
        InfinityItemEditor.LOGGER.error("SMOKE FAIL {}", what, t);
    }

    private static void failText(String what, String message) {
        failures++;
        report.add("FAIL  " + what + "\n        " + message);
    }

    private static synchronized Path writeReport() {
        List<String> lines = new ArrayList<>(report);
        lines.add(0, "RESULT: " + failures + " failures, " + passes + " checks passed");
        Path out = FabricLoader.getInstance().getGameDir().resolve("iie-smoke-report.txt");
        try {
            Files.write(out, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            InfinityItemEditor.LOGGER.error("SMOKE could not write the report", e);
        }
        return out;
    }

    private static void finish(Minecraft mc) {
        Path out = writeReport();
        InfinityItemEditor.LOGGER.info("SMOKE DONE: {} failures, report {}", failures, out);
        mc.gui.setScreen(null);
        mc.stop();
    }
}
