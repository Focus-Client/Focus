package unlegit.focus.utilities.impl.player;

import unlegit.focus.core.config.ConfigPaths;

import java.io.*;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public final class FriendUtils {

    private static final Set<String> friendsList = new LinkedHashSet<>();

    private FriendUtils() {
    }

    private static File friendsFile() {
        return new File(ConfigPaths.root(), "friends.txt");
    }

    public static void add(String name) {
        if (name != null && !name.isEmpty()) {
            friendsList.add(name.toLowerCase());
            saveFriends();
        }
    }

    public static void remove(String name) {
        if (name != null && !name.isEmpty()) {
            friendsList.remove(name.toLowerCase());
            saveFriends();
        }
    }

    public static boolean isFriend(String name) {
        return name != null && friendsList.contains(name.toLowerCase());
    }

    public static Set<String> getFriends() {
        return Collections.unmodifiableSet(friendsList);
    }

    public static void clear() {
        friendsList.clear();
        saveFriends();
    }

    public static void saveFriends() {
        File file = friendsFile();

        if (file.getParentFile() != null && !file.getParentFile().exists() && !file.getParentFile().mkdirs()) {
            return;
        }

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            for (String friend : friendsList) {
                writer.write(friend);
                writer.newLine();
            }
        } catch (IOException ignored) {
        }
    }

    public static void loadFriends() {
        friendsList.clear();

        File file = friendsFile();

        if (!file.exists()) {
            return;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;

            while ((line = reader.readLine()) != null) {
                if (!line.trim().isEmpty()) {
                    friendsList.add(line.trim().toLowerCase());
                }
            }
        } catch (IOException ignored) {
        }
    }

    public static void init() {
        loadFriends();
    }
}