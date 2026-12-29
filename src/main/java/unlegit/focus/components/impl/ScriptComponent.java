package unlegit.focus.components.impl;

import lombok.Getter;
import unlegit.focus.scripting.Handoff;

// Will he perform when he has money right in front of him?
public final class ScriptComponent {

    @Getter
    // im on melpoop client rn
    private final Handoff handoff = new Handoff();

    public ScriptComponent() {
        // im not doing allat in this fuckass folder
        handoff.start();
    }
}
