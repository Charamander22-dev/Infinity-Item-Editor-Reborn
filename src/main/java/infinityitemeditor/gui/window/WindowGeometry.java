package infinityitemeditor.gui.window;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;

/**
 * The small value types of the original's window system (screen/nbt: Size, EdgeInsets,
 * Constraints, ResizeEdge, Cursor), kept together.
 */
public final class WindowGeometry {
    private WindowGeometry() {
    }

    public record Size(int width, int height) {
        public static Size square(int size) {
            return new Size(size, size);
        }
    }

    public record EdgeInsets(int left, int top, int right, int bottom) {
        public static final EdgeInsets ZERO = new EdgeInsets(0, 0, 0, 0);

        public static EdgeInsets all(int v) {
            return new EdgeInsets(v, v, v, v);
        }

        public static EdgeInsets fromLTRB(int l, int t, int r, int b) {
            return new EdgeInsets(l, t, r, b);
        }
    }

    public record Constraints(int minWidth, int maxWidth, int minHeight, int maxHeight) {
        public static final Constraints NONE = new Constraints(0, Integer.MAX_VALUE, 0, Integer.MAX_VALUE);
    }

    /** The mouse cursors the original loaded from textures, mapped to the game's own cursors. */
    public enum Cursor {
        DEFAULT,
        HORIZONTAL_RESIZE,
        VERTICAL_RESIZE,
        DIAGONAL_RESIZE_NWSE,
        DIAGONAL_RESIZE_NESW;

        // GLFW 3.4 diagonal resize shapes; the game falls back to the four-way cursor without them.
        private static final int GLFW_RESIZE_NWSE_CURSOR = 0x36008;
        private static final int GLFW_RESIZE_NESW_CURSOR = 0x36009;
        private static CursorType nwse, nesw;

        public CursorType type() {
            return switch (this) {
                case DEFAULT -> CursorType.DEFAULT;
                case HORIZONTAL_RESIZE -> CursorTypes.RESIZE_EW;
                case VERTICAL_RESIZE -> CursorTypes.RESIZE_NS;
                case DIAGONAL_RESIZE_NWSE -> {
                    if (nwse == null) nwse = CursorType.createStandardCursor(GLFW_RESIZE_NWSE_CURSOR, "infinityitemeditor_nwse", CursorTypes.RESIZE_ALL);
                    yield nwse;
                }
                case DIAGONAL_RESIZE_NESW -> {
                    if (nesw == null) nesw = CursorType.createStandardCursor(GLFW_RESIZE_NESW_CURSOR, "infinityitemeditor_nesw", CursorTypes.RESIZE_ALL);
                    yield nesw;
                }
            };
        }
    }

    public enum ResizeEdge {
        LEFT(Cursor.HORIZONTAL_RESIZE), RIGHT(Cursor.HORIZONTAL_RESIZE),
        TOP(Cursor.VERTICAL_RESIZE), BOTTOM(Cursor.VERTICAL_RESIZE),
        TOPLEFT(Cursor.DIAGONAL_RESIZE_NWSE), BOTTOMRIGHT(Cursor.DIAGONAL_RESIZE_NWSE),
        TOPRIGHT(Cursor.DIAGONAL_RESIZE_NESW), BOTTOMLEFT(Cursor.DIAGONAL_RESIZE_NESW);

        public final Cursor cursor;

        ResizeEdge(Cursor cursor) {
            this.cursor = cursor;
        }

        public static ResizeEdge byEdges(boolean left, boolean right, boolean top, boolean bottom) {
            if (top && left) return TOPLEFT;
            if (top && right) return TOPRIGHT;
            if (bottom && left) return BOTTOMLEFT;
            if (bottom && right) return BOTTOMRIGHT;
            if (left) return LEFT;
            if (right) return RIGHT;
            if (top) return TOP;
            if (bottom) return BOTTOM;
            return null;
        }

        boolean left() {
            return this == LEFT || this == TOPLEFT || this == BOTTOMLEFT;
        }

        boolean right() {
            return this == RIGHT || this == TOPRIGHT || this == BOTTOMRIGHT;
        }

        boolean top() {
            return this == TOP || this == TOPLEFT || this == TOPRIGHT;
        }

        boolean bottom() {
            return this == BOTTOM || this == BOTTOMLEFT || this == BOTTOMRIGHT;
        }
    }
}
