package infinityitemeditor.gui.widget;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** An on/off button: "Label: on". */
public class StyledToggle extends StyledButton {
    private final Component label;
    private boolean value;
    private final Consumer<Boolean> onChange;

    public StyledToggle(int x, int y, int w, int h, Component label, boolean value, Consumer<Boolean> onChange) {
        super(x, y, w, h, label, null);
        this.label = label;
        this.value = value;
        this.onChange = onChange;
        this.action = input -> {
            this.value = !this.value;
            updateMessage();
            this.onChange.accept(this.value);
        };
        updateMessage();
    }

    public boolean value() {
        return value;
    }

    public void setValue(boolean value) {
        this.value = value;
        updateMessage();
    }

    private void updateMessage() {
        Component state = value
                ? Component.translatable("gui.toggle.on").withStyle(ChatFormatting.GREEN)
                : Component.translatable("gui.toggle.off").withStyle(ChatFormatting.RED);
        setMessage(Component.empty().append(label).append(": ").append(state));
    }
}
