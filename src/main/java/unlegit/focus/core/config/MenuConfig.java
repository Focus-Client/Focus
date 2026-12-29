package unlegit.focus.core.config;

import com.google.gson.JsonObject;

public class MenuConfig extends Config {

    private int background;

    public MenuConfig() {
        super("menu", ConfigPaths.root());
    }

    public int getBackground() {
        return background;
    }

    public void setBackground(int background) {
        this.background = background;
    }

    @Override
    public JsonObject save() {
        JsonObject object = new JsonObject();
        object.addProperty("Background", background);
        return object;
    }

    @Override
    public void load(JsonObject object) {
        if (object.has("Background")) {
            background = object.get("Background").getAsInt();
        }
    }
}
