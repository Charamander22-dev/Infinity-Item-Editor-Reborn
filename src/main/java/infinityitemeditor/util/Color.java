package infinityitemeditor.util;

/**
 * Mutable ARGB color with HSB helpers. Pure Java, no game classes.
 */
public class Color {
    protected int argb;

    public Color(int argb) {
        this.argb = argb;
    }

    public Color(int r, int g, int b) {
        this(0xFF000000 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF);
    }

    public Color(int a, int r, int g, int b) {
        setARGB(a, r, g, b);
    }

    public static Color fromHSB(float hue, float saturation, float brightness) {
        return new Color(HSBtoRGB(hue, saturation, brightness));
    }

    /** Same algorithm as java.awt.Color#HSBtoRGB, without loading AWT. Result is opaque. */
    public static int HSBtoRGB(float hue, float saturation, float brightness) {
        int r = 0, g = 0, b = 0;
        if (saturation == 0) {
            r = g = b = (int) (brightness * 255.0f + 0.5f);
        } else {
            float h = (hue - (float) Math.floor(hue)) * 6.0f;
            float f = h - (float) Math.floor(h);
            float p = brightness * (1.0f - saturation);
            float q = brightness * (1.0f - saturation * f);
            float t = brightness * (1.0f - (saturation * (1.0f - f)));
            switch ((int) h) {
                case 0 -> { r = (int) (brightness * 255.0f + 0.5f); g = (int) (t * 255.0f + 0.5f); b = (int) (p * 255.0f + 0.5f); }
                case 1 -> { r = (int) (q * 255.0f + 0.5f); g = (int) (brightness * 255.0f + 0.5f); b = (int) (p * 255.0f + 0.5f); }
                case 2 -> { r = (int) (p * 255.0f + 0.5f); g = (int) (brightness * 255.0f + 0.5f); b = (int) (t * 255.0f + 0.5f); }
                case 3 -> { r = (int) (p * 255.0f + 0.5f); g = (int) (q * 255.0f + 0.5f); b = (int) (brightness * 255.0f + 0.5f); }
                case 4 -> { r = (int) (t * 255.0f + 0.5f); g = (int) (p * 255.0f + 0.5f); b = (int) (brightness * 255.0f + 0.5f); }
                case 5 -> { r = (int) (brightness * 255.0f + 0.5f); g = (int) (p * 255.0f + 0.5f); b = (int) (q * 255.0f + 0.5f); }
                default -> { }
            }
        }
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Same algorithm as java.awt.Color#RGBtoHSB. */
    public static float[] RGBtoHSB(int r, int g, int b) {
        float hue, saturation, brightness;
        int cmax = Math.max(r, Math.max(g, b));
        int cmin = Math.min(r, Math.min(g, b));
        brightness = cmax / 255.0f;
        saturation = cmax != 0 ? (float) (cmax - cmin) / (float) cmax : 0;
        if (saturation == 0) {
            hue = 0;
        } else {
            float redc = (float) (cmax - r) / (float) (cmax - cmin);
            float greenc = (float) (cmax - g) / (float) (cmax - cmin);
            float bluec = (float) (cmax - b) / (float) (cmax - cmin);
            if (r == cmax) hue = bluec - greenc;
            else if (g == cmax) hue = 2.0f + redc - bluec;
            else hue = 4.0f + greenc - redc;
            hue = hue / 6.0f;
            if (hue < 0) hue = hue + 1.0f;
        }
        return new float[]{hue, saturation, brightness};
    }

    public Color setARGB(int a, int r, int g, int b) {
        return setInt((a & 0xFF) << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF);
    }

    public Color setRGB(int r, int g, int b) {
        return setInt(argb & 0xFF000000 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF);
    }

    public int getAlpha() { return argb >>> 24 & 0xFF; }
    public int getRed() { return argb >> 16 & 0xFF; }
    public int getGreen() { return argb >> 8 & 0xFF; }
    public int getBlue() { return argb & 0xFF; }

    public Color setAlpha(int a) { return setInt((a & 0xFF) << 24 | argb & 0x00FFFFFF); }
    public Color setRed(int v) { return setInt((v & 0xFF) << 16 | argb & 0xFF00FFFF); }
    public Color setGreen(int v) { return setInt((v & 0xFF) << 8 | argb & 0xFFFF00FF); }
    public Color setBlue(int v) { return setInt((v & 0xFF) | argb & 0xFFFFFF00); }

    public int getInt() { return argb; }
    public int getRGB() { return argb & 0xFFFFFF; }

    public Color setInt(int color) {
        argb = color;
        return this;
    }

    /** Moves the hue one step around the color wheel, keeping saturation and value. */
    public Color hueShift() {
        int r = getRed(), g = getGreen(), b = getBlue();
        if (r == g && r == b) return this;
        int min = Math.min(r, Math.min(g, b));
        int max = Math.max(r, Math.max(g, b));
        if (r == max && g != max) {
            if (b == min) setGreen(g + 1); else setBlue(b - 1);
        } else if (g == max && b != max) {
            if (r == min) setBlue(b + 1); else setRed(r - 1);
        } else if (b == max && r != max) {
            if (g == min) setRed(r + 1); else setGreen(g - 1);
        }
        return this;
    }

    public float[] getHSB() {
        return RGBtoHSB(getRed(), getGreen(), getBlue());
    }

    public float getHue() { return getHSB()[0]; }

    public float getValue() {
        return Math.max(getRed(), Math.max(getGreen(), getBlue())) / 255f;
    }

    public Color setValue(float value) {
        float max = Math.max(getRed(), Math.max(getGreen(), getBlue()));
        if (max == 0) {
            int v = (int) (value * 255);
            return setRGB(v, v, v);
        }
        float f = value / (max / 255f);
        return setRGB(clamp((int) (getRed() * f)), clamp((int) (getGreen() * f)), clamp((int) (getBlue() * f)));
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    public String getHexString() {
        return String.format("#%06X", getRGB());
    }

    public String getHexStringWithAlpha() {
        return String.format("#%08X", argb);
    }

    public Color copy() {
        return new Color(argb);
    }

    @Override
    public String toString() {
        return "Color[A:" + getAlpha() + ",R:" + getRed() + ",G:" + getGreen() + ",B:" + getBlue() + "]";
    }
}
