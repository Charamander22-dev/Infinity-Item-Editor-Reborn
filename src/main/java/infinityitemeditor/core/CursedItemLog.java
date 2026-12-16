package infinityitemeditor.core;

import infinityitemeditor.InfinityItemEditor;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * Remembers the last items sent to the server in creative mode. When a server such as TotalFreedom
 * answers "A cursed item was removed.", the items sent just before are written to the game log with
 * their full data and what {@link ServerSafety} finds wrong with them, so the reason can be found.
 */
public final class CursedItemLog {
    private static final long WINDOW_MS = 3000;
    private static final ArrayDeque<Sent> recent = new ArrayDeque<>();
    private static long lastDump;

    private record Sent(long time, ItemStack stack, String how) {
    }

    private CursedItemLog() {
    }

    /** Called for every creative slot / drop packet the client sends. */
    public static void sent(ItemStack stack, String how) {
        if (stack == null || stack.isEmpty()) return;
        long now = System.currentTimeMillis();
        prune(now);
        recent.addLast(new Sent(now, stack.copy(), how));
        while (recent.size() > 8) recent.pollFirst();
    }

    private static void prune(long now) {
        Iterator<Sent> it = recent.iterator();
        while (it.hasNext()) {
            if (now - it.next().time > WINDOW_MS) it.remove();
        }
    }

    /** Called for every server message; logs the recent items when it is the removal notice. */
    public static void message(Component message) {
        String text = message.getString().toLowerCase(java.util.Locale.ROOT);
        if (!text.contains("cursed item") && !text.contains("cursed container")) return;
        long now = System.currentTimeMillis();
        if (now - lastDump < 1000) return;
        lastDump = now;
        prune(now);
        if (recent.isEmpty()) {
            InfinityItemEditor.LOGGER.warn("[CursedItemLog] Server removed an item, but none was sent in the last {} ms.", WINDOW_MS);
            return;
        }
        Minecraft client = Minecraft.getInstance();
        var server = client.getCurrentServer();
        InfinityItemEditor.LOGGER.warn("[CursedItemLog] Server: brand={}, version={}, protocol={} (client protocol {})",
                client.getConnection() != null ? client.getConnection().serverBrand() : "?",
                server != null ? server.version.getString() : "?",
                server != null ? server.protocol : -1,
                net.minecraft.SharedConstants.getCurrentVersion().protocolVersion());
        int n = 0;
        for (Sent s : recent) {
            n++;
            String snbt;
            try {
                snbt = ItemData.toTag(s.stack).toString();
            } catch (RuntimeException e) {
                snbt = "<could not encode: " + e + ">";
            }
            StringBuilder problems = new StringBuilder();
            for (Component p : ServerSafety.problems(s.stack)) problems.append("\n    - ").append(p.getString());
            InfinityItemEditor.LOGGER.warn("[CursedItemLog] Item #{} ({}, {} ms before the notice): {}\n  data: {}\n  editor checks:{}",
                    n, s.how, now - s.time, s.stack.getHoverName().getString(), snbt,
                    problems.isEmpty() ? " none found" : problems);
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.sendOverlayMessage(Component.translatable("gui.cursedlog.logged", n));
    }
}
