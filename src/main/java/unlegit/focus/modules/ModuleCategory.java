package unlegit.focus.modules;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ModuleCategory {

    COMBAT("Combat", "D"),
    PLAYER("Player", "B"),
    MOVEMENT("Movement", "A"),
    VISUAL("Visual", "C"),
    EXPLOITS("Exploits", "J"),
    GHOST("Ghost", "N");

    private final String name;

    private final String icon;
}