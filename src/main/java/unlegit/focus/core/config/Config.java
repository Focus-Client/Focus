package unlegit.focus.core.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

public abstract class Config {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final JsonParser JSON_PARSER = new JsonParser();

    private final String name;
    private final File file;

    protected Config(String name, File directory) {
        this.name = name;
        this.file = new File(directory, name + ".json");

        if (!directory.exists() && !directory.mkdirs()) {
            return;
        }

        if (!file.exists()) {
            try {
                file.createNewFile();
            } catch (IOException ignored) {
            }
        }
    }

    public String getName() {
        return name;
    }

    public File getFile() {
        return file;
    }

    public boolean exists() {
        return file.exists() && file.length() > 0;
    }

    public boolean saveToFile() {
        try (FileWriter writer = new FileWriter(file)) {
            writer.write(GSON.toJson(save()));
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public boolean loadFromFile() {
        if (!exists()) {
            return false;
        }

        try (FileReader reader = new FileReader(file)) {
            JsonElement element = JSON_PARSER.parse(reader);

            if (element == null || !element.isJsonObject()) {
                return false;
            }

            load(element.getAsJsonObject());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public abstract JsonObject save();

    public abstract void load(JsonObject object);
}