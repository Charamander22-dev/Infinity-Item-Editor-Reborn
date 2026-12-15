package infinityitemeditor.core;

import infinityitemeditor.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;

/**
 * Keeps you inside the automatic punishment limits of servers such as TotalFreedom (TotalFreedomMod).
 * Their AutoEject kicks and then bans for these, by default:
 * <ul>
 *   <li>moving faster than 100 blocks a second horizontally ("moving too quickly across chunks"),</li>
 *   <li>15 chat messages or commands within one second (AntiSpam),</li>
 *   <li>32 item drops within one second (AntiDrop).</li>
 * </ul>
 * Only on multiplayer servers: singleplayer is never limited.
 */
public final class ServerGuard {
    /** At most this many commands sent by the editor in any second. */
    private static final int MAX_COMMANDS_PER_SECOND = 6;
    /** At most this many drops by the editor in any second. */
    private static final int MAX_DROPS_PER_SECOND = 10;
    private static final ArrayDeque<Long> commands = new ArrayDeque<>();
    private static final ArrayDeque<Long> drops = new ArrayDeque<>();

    private ServerGuard() {
    }

    /** True on a multiplayer server with the guard on. */
    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return Config.get().serverGuard && mc.getConnection() != null && !mc.hasSingleplayerServer();
    }

    /** The guard's horizontal speed limit, in blocks a second. */
    public static double maxSpeed() {
        return Config.get().serverGuardMaxSpeed;
    }

    /**
     * Shortens one tick of movement of you (or the vehicle you ride) so you never go faster
     * than the limit. Called from Entity.move.
     */
    public static Vec3 capMove(Entity entity, Vec3 delta) {
        if (!active()) return delta;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || (entity != player && entity != player.getRootVehicle())) return delta;
        double perTick = maxSpeed() / 20.0;
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        if (horizontal <= perTick || horizontal == 0) return delta;
        double scale = perTick / horizontal;
        // Keep the momentum below the limit too, so the next tick does not start over it.
        Vec3 motion = entity.getDeltaMovement();
        double motionH = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        if (motionH > perTick) {
            double s = perTick / motionH;
            entity.setDeltaMovement(motion.x * s, motion.y, motion.z * s);
        }
        return new Vec3(delta.x * scale, delta.y, delta.z * scale);
    }

    /** Whether the editor may send a command now; false means wait a moment. */
    public static boolean allowCommand() {
        return take(commands, MAX_COMMANDS_PER_SECOND);
    }

    /** Whether the editor may drop an item now; false means wait a moment. */
    public static boolean allowDrop() {
        return take(drops, MAX_DROPS_PER_SECOND);
    }

    private static boolean take(ArrayDeque<Long> window, int max) {
        if (!active()) return true;
        long now = System.currentTimeMillis();
        while (!window.isEmpty() && now - window.peekFirst() >= 1000) window.pollFirst();
        if (window.size() >= max) return false;
        window.addLast(now);
        return true;
    }
}
