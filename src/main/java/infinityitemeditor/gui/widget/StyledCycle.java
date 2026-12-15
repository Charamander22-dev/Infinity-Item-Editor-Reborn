package infinityitemeditor.gui.widget;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Cycles through a list of values. Left click goes forward, Shift+click goes back. */
public class StyledCycle<T> extends StyledButton {
    private final List<T> values;
    private final Function<T, Component> names;
    private final Component label;
    private int index;

    public StyledCycle(int x, int y, int w, int h, Component label, List<T> values, T current, Function<T, Component> names, Consumer<T> onChange) {
        super(x, y, w, h, label, null);
        this.values = values;
        this.names = names;
        this.label = label;
        this.index = Math.max(0, values.indexOf(current));
        this.action = input -> {
            if (this.values.isEmpty()) return;
            int step = input.hasShiftDown() ? -1 : 1;
            index = Math.floorMod(index + step, this.values.size());
            updateMessage();
            onChange.accept(this.values.get(index));
        };
        updateMessage();
    }

    public T value() {
        return values.isEmpty() ? null : values.get(index);
    }

    private void updateMessage() {
        if (values.isEmpty()) {
            setMessage(label);
            return;
        }
        Component name = names.apply(values.get(index));
        // Labels like "Glint: %s" carry their own slot for the value: fill it instead of appending.
        if (label != null && label.getContents() instanceof TranslatableContents tc && tc.getArgs().length == 0
                && Language.getInstance().getOrDefault(tc.getKey()).contains("%")) {
            setMessage(Component.translatable(tc.getKey(), name).withStyle(label.getStyle()));
            return;
        }
        setMessage(label == null || label.getString().isEmpty() ? name : Component.empty().append(label).append(": ").append(name));
    }
}
