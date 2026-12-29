package unlegit.focus.core.config;

import unlegit.focus.Focus;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class ConfigPaths {

    public static final String DEFAULT_PROFILE = "default";
    public static final String EXTENSION = ".json";

    private ConfigPaths() {
    }

    public static File root() {
        return new File(Focus.NAME);
    }

    public static File modules() {
        return new File(root(), "configs");
    }

    public static File visuals() {
        return new File(root(), "visuals");
    }

    public static List<String> profiles(File directory) {
        List<String> names = new ArrayList<>();
        File[] files = directory.listFiles();

        if (files == null) {
            return names;
        }

        for (File file : files) {
            String fileName = file.getName();

            if (fileName.endsWith(EXTENSION)) {
                names.add(fileName.substring(0, fileName.length() - EXTENSION.length()));
            }
        }

        return names;
    }

    public static List<String> moduleProfiles() {
        return profiles(modules());
    }

    public static List<String> visualsProfiles() {
        return profiles(visuals());
    }

    public static boolean delete(File directory, String name) {
        File file = new File(directory, name + EXTENSION);
        return file.exists() && file.delete();
    }
}