package unlegit.focus.modules;

import unlegit.focus.Focus;
import unlegit.focus.core.settings.impl.ModeSetting;

import java.util.function.Consumer;
import java.util.function.Function;

public final class ModeHelper<E extends Enum<E>, M> {

    private final ModeSetting<E> setting;
    private final Function<E, M> factory;
    private final Consumer<M> onSwitch;

    private M current;
    private E currentValue;

    public ModeHelper(ModeSetting<E> setting, Function<E, M> factory, Consumer<M> onSwitch) {
        this.setting = setting;
        this.factory = factory;
        this.onSwitch = onSwitch;
    }

    public void enable() {
        ensure();
    }

    public void tick(Module owner) {
        if (owner.getSuffix() != setting.getValue().toString()) {
            owner.setSuffix(setting.getValue().toString());
        }

        ensure();
    }

    public void disable() {
        if (this.current != null) {
            Focus.INSTANCE.getEventBus().unsubscribe(this.current);
            this.onSwitch.accept(this.current);
            this.current = null;
            this.currentValue = null;
        }
    }

    private void ensure() {
        E value = setting.getValue();

        if (this.current == null || this.currentValue != value) {
            if (this.current != null) {
                Focus.INSTANCE.getEventBus().unsubscribe(this.current);
                this.onSwitch.accept(this.current);
            }

            this.current = this.factory.apply(value);
            this.currentValue = value;
            Focus.INSTANCE.getEventBus().subscribe(this.current);
        }
    }
}
