package infinityitemeditor.gui.widget;

import infinityitemeditor.compat.McCompat;
import infinityitemeditor.core.DyeColors;
import infinityitemeditor.core.Maths;
import infinityitemeditor.gui.GuiUtil;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A live 3D preview of a firework, simulated the way the game does it: the rocket climbs for its
 * flight duration (10 x (flight + 1) ticks and a few random ones, speeding up each tick), then each
 * explosion bursts two ticks after the last, with the game's own ball, star, creeper and burst
 * patterns, spark drag and gravity, fade colors, trails and twinkle. Drag to turn it, scroll to
 * zoom, click to launch again. It replays on its own.
 */
public class FireworkShow {
    private static final double[][] CREEPER = {
            {0.0, 0.2}, {0.2, 0.2}, {0.2, 0.6}, {0.6, 0.6}, {0.6, 0.2}, {0.2, 0.2}, {0.2, 0.0}, {0.4, 0.0}, {0.4, -0.6}, {0.2, -0.6}, {0.2, -0.4}, {0.0, -0.4}};
    private static final double[][] STAR = {
            {0.0, 1.0}, {0.3455, 0.309}, {0.9511, 0.309}, {0.3795918367346939, -0.12653061224489795},
            {0.6122448979591837, -0.8040816326530612}, {0.0, -0.35918367346938773}};
    private static final int MAX_SPARKS = 5000;
    private static final ItemStack ROCKET = new ItemStack(Items.FIREWORK_ROCKET);
    /** Sound on or off, for every show. */
    public static boolean sound = true;

    private static final class Spark {
        double x, y, z, px, py, pz, xd, yd, zd;
        float r = 1, g = 1, b = 1, fr, fg, fb, alpha = 0.99f;
        boolean fade, trail, twinkle;
        int age, lifetime;
    }

    private record Flash(double x, double y, double z, int rgb, int[] age) {
    }

    private final Random random = new Random();
    private final List<Spark> sparks = new ArrayList<>();
    private final List<Flash> flashes = new ArrayList<>();

    private boolean rocketMode;
    private int flight;
    private List<FireworkExplosion> explosions = List.of();

    // The rocket
    private boolean flying;
    private double rx, ry, rz, rpx, rpy, rpz, rxd, ryd, rzd;
    private int rLife, rLifetime;
    // The starter (the explosions bursting one after another)
    private boolean starting;
    private double sx, sy, sz, sxd, syd, szd;
    private int sLife, sLifetime;
    private boolean twinkleDelay;
    private int idle;

    // The camera
    private double focusY, prevFocusY;
    private float yaw = 30, pitch = 12, zoom = 1;
    private long lastDrag = -100000;
    private long lastMillis = -1;
    private double tickAccumulator;
    private boolean dragging;

    /** Sets what to show; the show starts again when it changed. */
    public void set(boolean rocket, int flight, List<FireworkExplosion> explosions) {
        if (rocket != rocketMode || flight != this.flight || !explosions.equals(this.explosions)) {
            this.rocketMode = rocket;
            this.flight = flight;
            this.explosions = List.copyOf(explosions);
            restart();
        }
    }

    public void restart() {
        sparks.clear();
        flashes.clear();
        starting = false;
        idle = 0;
        if (rocketMode) {
            flying = true;
            rx = ry = rz = rpx = rpy = rpz = 0;
            rxd = random.nextGaussian() * 0.001;
            ryd = 0.05;
            rzd = random.nextGaussian() * 0.001;
            rLife = 0;
            rLifetime = 10 * (flight + 1) + random.nextInt(6) + random.nextInt(7);
            focusY = prevFocusY = viewBlocks() * 0.35;
            play(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0f);
        } else {
            flying = false;
            focusY = prevFocusY = 0;
            startExplosions(0, 0, 0, 0, 0, 0);
        }
    }

    private void startExplosions(double x, double y, double z, double xd, double yd, double zd) {
        if (explosions.isEmpty()) return;
        starting = true;
        sx = x;
        sy = y;
        sz = z;
        sxd = xd;
        syd = yd;
        szd = zd;
        sLife = 0;
        sLifetime = explosions.size() * 2 - 1;
        twinkleDelay = false;
        for (FireworkExplosion e : explosions) {
            if (e.hasTwinkle()) {
                twinkleDelay = true;
                sLifetime += 15;
                break;
            }
        }
    }

    private static void play(Object event, float pitch) {
        if (!sound) return;
        var manager = Minecraft.getInstance().getSoundManager();
        if (event instanceof net.minecraft.sounds.SoundEvent e) manager.play(McCompat.uiSound(e, pitch));
        else if (event instanceof net.minecraft.core.Holder<?> h && h.value() instanceof net.minecraft.sounds.SoundEvent e) manager.play(McCompat.uiSound(e, pitch));
    }

    private double viewBlocks() {
        return (rocketMode ? 18.0 : 14.0) / zoom;
    }

    // ---------------------------------------------------------------- simulation

    private void tick() {
        prevFocusY = focusY;
        if (System.currentTimeMillis() - lastDrag > 2500 && !dragging) yaw += 0.6f;
        if (flying) tickRocket();
        if (starting) tickStarter();
        for (int i = sparks.size() - 1; i >= 0; i--) {
            if (tickSpark(sparks.get(i))) sparks.remove(i);
        }
        for (int i = flashes.size() - 1; i >= 0; i--) {
            if (++flashes.get(i).age()[0] > 4) flashes.remove(i);
        }
        if (!flying && !starting && sparks.isEmpty() && flashes.isEmpty()) {
            if (++idle > 25) restart();
        }
    }

    private void tickRocket() {
        rpx = rx;
        rpy = ry;
        rpz = rz;
        rxd *= 1.15;
        rzd *= 1.15;
        ryd += 0.04;
        rx += rxd;
        ry += ryd;
        rz += rzd;
        rLife++;
        Spark s = spark(rx, ry - 0.3, rz, random.nextGaussian() * 0.05, -ryd * 0.5, random.nextGaussian() * 0.05);
        if (s != null) s.alpha = 0.99f;
        // The camera follows the rocket up, keeping the ground in view at first.
        focusY = Math.max(focusY, ry);
        if (rLife > rLifetime) {
            flying = false;
            startExplosions(rx, ry, rz, rxd, ryd, rzd);
            if (explosions.isEmpty()) play(SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f);
        }
    }

    private void tickStarter() {
        if (sLife == 0) {
            boolean large = explosions.size() >= 3 || explosions.stream().anyMatch(e -> e.shape() == FireworkExplosion.Shape.LARGE_BALL);
            play(large ? SoundEvents.FIREWORK_ROCKET_LARGE_BLAST : SoundEvents.FIREWORK_ROCKET_BLAST, 0.95f + random.nextFloat() * 0.1f);
        }
        if (sLife % 2 == 0 && sLife / 2 < explosions.size()) {
            FireworkExplosion e = explosions.get(sLife / 2);
            IntList colors = e.colors().isEmpty() ? IntList.of(DyeColors.firework(DyeColor.BLACK)) : e.colors();
            switch (e.shape()) {
                case SMALL_BALL -> ball(0.25, 2, colors, e);
                case LARGE_BALL -> ball(0.5, 4, colors, e);
                case STAR -> shape(0.5, STAR, colors, e, false);
                case CREEPER -> shape(0.5, CREEPER, colors, e, true);
                case BURST -> burst(colors, e);
            }
            flashes.add(new Flash(sx, sy, sz, colors.getInt(0), new int[]{0}));
        }
        sLife++;
        if (sLife > sLifetime) {
            if (twinkleDelay) play(SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.9f + random.nextFloat() * 0.15f);
            starting = false;
        }
    }

    /** One spark tick; true when it is gone. */
    private boolean tickSpark(Spark s) {
        s.px = s.x;
        s.py = s.y;
        s.pz = s.z;
        if (s.age++ >= s.lifetime) return true;
        s.yd -= 0.04 * 0.1;
        s.x += s.xd;
        s.y += s.yd;
        s.z += s.zd;
        if (rocketMode && s.y < 0) {
            // The ground.
            s.y = 0;
            s.yd = 0;
            s.xd *= 0.7;
            s.zd *= 0.7;
        }
        s.xd *= 0.91;
        s.yd *= 0.91;
        s.zd *= 0.91;
        if (s.age > s.lifetime / 2) {
            s.alpha = 1.0f - ((float) s.age - s.lifetime / 2f) / s.lifetime;
            if (s.fade) {
                s.r += (s.fr - s.r) * 0.2f;
                s.g += (s.fg - s.g) * 0.2f;
                s.b += (s.fb - s.b) * 0.2f;
            }
        }
        if (s.trail && s.age < s.lifetime / 2 && (s.age + s.lifetime) % 2 == 0) {
            Spark t = spark(s.x, s.y, s.z, 0, 0, 0);
            if (t != null) {
                t.r = s.r;
                t.g = s.g;
                t.b = s.b;
                t.age = t.lifetime / 2;
                t.fade = s.fade;
                t.fr = s.fr;
                t.fg = s.fg;
                t.fb = s.fb;
                t.twinkle = s.twinkle;
            }
        }
        return false;
    }

    private Spark spark(double x, double y, double z, double xd, double yd, double zd) {
        if (sparks.size() >= MAX_SPARKS) return null;
        Spark s = new Spark();
        s.x = s.px = x;
        s.y = s.py = y;
        s.z = s.pz = z;
        s.xd = xd;
        s.yd = yd;
        s.zd = zd;
        s.lifetime = 48 + random.nextInt(12);
        sparks.add(s);
        return s;
    }

    private void colored(double xd, double yd, double zd, IntList colors, FireworkExplosion e) {
        Spark s = spark(sx, sy, sz, xd, yd, zd);
        if (s == null) return;
        s.trail = e.hasTrail();
        s.twinkle = e.hasTwinkle();
        int rgb = colors.getInt(random.nextInt(colors.size()));
        s.r = ((rgb >> 16) & 0xFF) / 255f;
        s.g = ((rgb >> 8) & 0xFF) / 255f;
        s.b = (rgb & 0xFF) / 255f;
        if (!e.fadeColors().isEmpty()) {
            int f = e.fadeColors().getInt(random.nextInt(e.fadeColors().size()));
            s.fr = ((f >> 16) & 0xFF) / 255f;
            s.fg = ((f >> 8) & 0xFF) / 255f;
            s.fb = (f & 0xFF) / 255f;
            s.fade = true;
        }
    }

    private void ball(double speed, int steps, IntList colors, FireworkExplosion e) {
        for (int y = -steps; y <= steps; y++) {
            for (int x = -steps; x <= steps; x++) {
                for (int z = -steps; z <= steps; z++) {
                    double xa = x + (random.nextDouble() - random.nextDouble()) * 0.5;
                    double ya = y + (random.nextDouble() - random.nextDouble()) * 0.5;
                    double za = z + (random.nextDouble() - random.nextDouble()) * 0.5;
                    double len = Math.sqrt(xa * xa + ya * ya + za * za) / speed + random.nextGaussian() * 0.05;
                    colored(xa / len, ya / len, za / len, colors, e);
                    if (y != -steps && y != steps && x != -steps && x != steps) z += steps * 2 - 1;
                }
            }
        }
    }

    private void shape(double speed, double[][] coords, IntList colors, FireworkExplosion e, boolean flat) {
        double ox0 = coords[0][0], oy0 = coords[0][1];
        colored(ox0 * speed, oy0 * speed, 0, colors, e);
        float baseAngle = random.nextFloat() * (float) Math.PI;
        double mod = flat ? 0.034 : 0.34;
        for (int step = 0; step < 3; step++) {
            double angle = baseAngle + step * (float) Math.PI * mod;
            double ox = ox0, oy = oy0;
            for (int c = 1; c < coords.length; c++) {
                double tx = coords[c][0], ty = coords[c][1];
                for (double sub = 0.25; sub <= 1.0; sub += 0.25) {
                    double xa = Mth.lerp(sub, ox, tx) * speed;
                    double ya = Mth.lerp(sub, oy, ty) * speed;
                    double za = xa * Math.sin(angle);
                    xa *= Math.cos(angle);
                    for (double flip = -1; flip <= 1; flip += 2) colored(xa * flip, ya, za * flip, colors, e);
                }
                ox = tx;
                oy = ty;
            }
        }
    }

    private void burst(IntList colors, FireworkExplosion e) {
        double offX = random.nextGaussian() * 0.05, offZ = random.nextGaussian() * 0.05;
        for (int i = 0; i < 70; i++) {
            colored(sxd * 0.5 + random.nextGaussian() * 0.15 + offX, syd * 0.5 + random.nextDouble() * 0.5,
                    szd * 0.5 + random.nextGaussian() * 0.15 + offZ, colors, e);
        }
    }

    // ---------------------------------------------------------------- drawing

    private int px, py, pw, ph;

    public void render(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, int mouseX, int mouseY) {
        px = x;
        py = y;
        pw = w;
        ph = h;
        long now = Util.getMillis();
        if (lastMillis < 0) lastMillis = now;
        tickAccumulator += (now - lastMillis) / 50.0;
        lastMillis = now;
        int ticks = 0;
        while (tickAccumulator >= 1 && ticks < 10) {
            tick();
            tickAccumulator -= 1;
            ticks++;
        }
        if (tickAccumulator > 1) tickAccumulator = 0;
        float pt = (float) tickAccumulator;

        g.fillGradient(x, y, x + w, y + h, 0xFF03050F, 0xFF111833);
        g.outline(x, y, w, h, 0xFF2A3355);
        g.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
        // Stars of the night sky, fixed in the panel.
        for (int i = 0; i < 40; i++) {
            int hx = (int) ((i * 73856093L ^ 0x5bd1e995L) & 0x7FFFFFFF) % Math.max(1, w - 2);
            int hy = (int) ((i * 19349663L ^ 0x27d4eb2dL) & 0x7FFFFFFF) % Math.max(1, h - 2);
            g.fill(x + 1 + hx, y + 1 + hy, x + 2 + hx, y + 2 + hy, (i % 3 == 0) ? 0x90FFFFFF : 0x50FFFFFF);
        }

        double fy = Mth.lerp(pt, prevFocusY, focusY);
        double scale = h / viewBlocks();
        double dist = viewBlocks() * 1.6;
        float cyaw = Mth.cos(yaw * Mth.DEG_TO_RAD), syaw = Mth.sin(yaw * Mth.DEG_TO_RAD);
        float cp = Mth.cos(pitch * Mth.DEG_TO_RAD), sp = Mth.sin(pitch * Mth.DEG_TO_RAD);
        double cx = x + w / 2.0, cy = y + h / 2.0;
        double[] out = new double[3];
        Projector proj = (wx, wy, wz) -> {
            double rxw = wx, ryw = wy - fy, rzw = wz;
            double x1 = rxw * cyaw - rzw * syaw;
            double z1 = rxw * syaw + rzw * cyaw;
            double y2 = ryw * cp - z1 * sp;
            double z2 = ryw * sp + z1 * cp;
            if (dist + z2 < 0.5) return false;
            double k = dist / (dist + z2);
            out[0] = cx + x1 * scale * k;
            out[1] = cy - y2 * scale * k;
            out[2] = k;
            return true;
        };

        if (rocketMode) {
            // The ground, as a grid of dots.
            for (int gx = -8; gx <= 8; gx += 2) {
                for (int gz = -8; gz <= 8; gz += 2) {
                    if (proj.project(gx, 0, gz)) {
                        int s = Math.max(1, (int) Math.round(out[2]));
                        g.fill((int) out[0], (int) out[1], (int) out[0] + s, (int) out[1] + s, 0x60A0B0FF);
                    }
                }
            }
        }

        for (Flash f : flashes) {
            if (!proj.project(f.x(), f.y(), f.z())) continue;
            float age = f.age()[0] + pt;
            float size = 7.1f * Mth.sin((age - 1.0f) * 0.25f * (float) Math.PI);
            float alpha = 0.6f - (age - 1.0f) * 0.125f;
            if (size <= 0 || alpha <= 0) continue;
            int radius = (int) (size * 0.5 * scale * out[2]);
            for (int ring = 4; ring >= 1; ring--) {
                int rr = radius * ring / 4;
                int a = (int) (alpha * 255 * 0.22f);
                g.fill((int) out[0] - rr, (int) out[1] - rr, (int) out[0] + rr, (int) out[1] + rr, (a << 24) | (f.rgb() & 0xFFFFFF));
            }
        }

        boolean glow = sparks.size() < 2500;
        for (Spark s : sparks) {
            if (s.twinkle && s.age >= s.lifetime / 3 && (s.age + s.lifetime) / 3 % 2 != 0) continue;
            if (!proj.project(Mth.lerp(pt, s.px, s.x), Mth.lerp(pt, s.py, s.y), Mth.lerp(pt, s.pz, s.z))) continue;
            float life = 1f - (float) s.age / s.lifetime * 0.6f;
            int size = Math.max(1, (int) Math.round(0.11 * scale * out[2] * life));
            int a = Maths.clamp((int) (s.alpha * 255), 0, 255);
            int rgb = ((int) (Maths.clamp(s.r, 0, 1) * 255) << 16) | ((int) (Maths.clamp(s.g, 0, 1) * 255) << 8) | (int) (Maths.clamp(s.b, 0, 1) * 255);
            int sx0 = (int) out[0], sy0 = (int) out[1];
            if (glow) {
                int gs = size + 1;
                g.fill(sx0 - gs, sy0 - gs, sx0 + size + gs, sy0 + size + gs, ((a / 6) << 24) | rgb);
            }
            g.fill(sx0, sy0, sx0 + size, sy0 + size, (a << 24) | rgb);
        }

        if (flying && proj.project(Mth.lerp(pt, rpx, rx), Mth.lerp(pt, rpy, ry), Mth.lerp(pt, rpz, rz))) {
            float s = (float) Math.max(0.4, 0.7 * scale * out[2] / 16.0);
            g.pose().pushMatrix();
            g.pose().translate((float) out[0], (float) out[1]);
            g.pose().scale(s, s);
            g.pose().rotate(-0.785f);
            g.item(ROCKET, -8, -8);
            g.pose().popMatrix();
        }
        g.disableScissor();

        // Overlay: sound switch and hints.
        boolean overSound = GuiUtil.inside(mouseX, mouseY, x + w - 14, y + 2, 12, 12);
        g.text(font, sound ? "♪" : "×", x + w - 11, y + 4, overSound ? 0xFFFFFF55 : 0xFFB0B0B0);
        if (rocketMode && explosions.isEmpty()) {
            g.centeredText(font, Component.translatable("gui.fireworks.preview.noexplosions"), x + w / 2, y + 6, 0xFFFFFF55);
        }
        if (GuiUtil.inside(mouseX, mouseY, x, y, w, h)) {
            g.text(font, Component.translatable("gui.fireworks.preview.help"), x + 3, y + h - 11, 0xFF8090B0);
            if (overSound) g.setTooltipForNextFrame(font, Component.translatable("gui.fireworks.preview.sound"), mouseX, mouseY);
        }
    }

    @FunctionalInterface
    private interface Projector {
        boolean project(double x, double y, double z);
    }

    // ---------------------------------------------------------------- input

    private boolean inside(double mx, double my) {
        return mx >= px && my >= py && mx < px + pw && my < py + ph;
    }

    private double pressX, pressY;

    public boolean mouseClicked(double mx, double my) {
        if (!inside(mx, my)) return false;
        if (GuiUtil.inside((int) mx, (int) my, px + pw - 14, py + 2, 12, 12)) {
            sound = !sound;
            return true;
        }
        dragging = true;
        pressX = mx;
        pressY = my;
        return true;
    }

    public boolean mouseDragged(double mx, double my, double dx, double dy) {
        if (!dragging) return false;
        yaw += (float) dx * 1.2f;
        pitch = Maths.clamp(pitch + (float) dy * 0.8f, -80, 80);
        lastDrag = System.currentTimeMillis();
        return true;
    }

    public boolean mouseReleased(double mx, double my) {
        if (!dragging) return false;
        dragging = false;
        // A click without a drag launches again.
        if (Math.abs(mx - pressX) < 3 && Math.abs(my - pressY) < 3) restart();
        return true;
    }

    public boolean mouseScrolled(double mx, double my, double amount) {
        if (!inside(mx, my)) return false;
        zoom = Maths.clamp(zoom * (amount > 0 ? 1.15f : 1 / 1.15f), 0.3f, 4f);
        return true;
    }
}
