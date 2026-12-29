package unlegit.focus.core.gui.main.status;

import net.minecraft.item.ItemStack;

public record StatusEntry(Kind kind, String title, String body, ItemStack icon, long expiresAtMillis) {

    public enum Kind {
        SEASONAL, DEV
    }

    public boolean isExpired(long now) {
        return expiresAtMillis > 0L && now >= expiresAtMillis;
    }
}