package unlegit.focus.core.gui.main.status;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

public final class DevMessages {

    private static final List<StatusEntry> ENTRIES = new CopyOnWriteArrayList<>();

    private DevMessages() {
    }

    public static void post(String title, String body) {
        post(title, body, 0L);
    }

    public static void post(String title, String body, long durationMillis) {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(body, "body");

        long expiresAt = durationMillis > 0L ? System.currentTimeMillis() + durationMillis : 0L;

        remove(title);
        ENTRIES.add(new StatusEntry(StatusEntry.Kind.DEV, title, body, new ItemStack(Items.paper), expiresAt));
    }

    public static void remove(String title) {
        ENTRIES.removeIf(entry -> entry.title().equals(title));
    }

    public static void clear() {
        ENTRIES.clear();
    }

    public static List<StatusEntry> active() {
        long now = System.currentTimeMillis();
        ENTRIES.removeIf(entry -> entry.isExpired(now));

        return List.copyOf(ENTRIES);
    }
}