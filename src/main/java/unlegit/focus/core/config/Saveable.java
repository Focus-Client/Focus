package unlegit.focus.core.config;

import com.google.gson.JsonObject;

public interface Saveable {

    JsonObject save();

    void load(JsonObject object);
}