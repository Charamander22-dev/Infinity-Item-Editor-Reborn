package infinityitemeditor.core;

/**
 * Clamping as the old {@code Mth.clamp} did it, which newer Minecraft versions dropped: a value
 * below {@code min} becomes {@code min}, otherwise it is capped at {@code max}. Unlike
 * {@link Math#clamp}, it never throws when {@code max < min}.
 */
public final class Maths {
    private Maths() {
    }

    public static int clamp(int value, int min, int max) {
        return value < min ? min : Math.min(value, max);
    }

    public static long clamp(long value, long min, long max) {
        return value < min ? min : Math.min(value, max);
    }

    public static float clamp(float value, float min, float max) {
        return value < min ? min : Math.min(value, max);
    }

    public static double clamp(double value, double min, double max) {
        return value < min ? min : Math.min(value, max);
    }
}
