package unlegit.focus.core.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import unlegit.focus.core.settings.Setting;
import unlegit.focus.core.settings.impl.*;

import java.util.ArrayList;
import java.util.List;

public final class ConfigValues {

    private ConfigValues() {
    }

    public static JsonElement write(Setting<?> setting) {
        if (setting instanceof BoolSetting) {
            return new JsonPrimitive(((BoolSetting) setting).getValue());
        }

        if (setting instanceof NumberSetting) {
            return new JsonPrimitive(((NumberSetting) setting).getValue());
        }

        if (setting instanceof ColorSetting) {
            return new JsonPrimitive(((ColorSetting) setting).getValue());
        }

        if (setting instanceof BindSetting) {
            return new JsonPrimitive(((BindSetting) setting).getValue());
        }

        if (setting instanceof ModeSetting) {
            return new JsonPrimitive(((ModeSetting<?>) setting).getName());
        }

        if (setting instanceof MultiModeSetting) {
            JsonArray array = new JsonArray();

            for (Enum<?> value : ((MultiModeSetting<?>) setting).getValue()) {
                array.add(new JsonPrimitive(value.name()));
            }

            return array;
        }

        if (setting instanceof StringSetting) {
            return new JsonPrimitive(((StringSetting) setting).getValue());
        }

        if (setting instanceof HotbarLayoutSetting) {
            JsonArray array = new JsonArray();

            for (int slot : ((HotbarLayoutSetting) setting).getValue()) {
                array.add(new JsonPrimitive(slot));
            }

            return array;
        }

        if (setting instanceof BedDefenseSetting) {
            return ((BedDefenseSetting) setting).toJson();
        }

        return new JsonPrimitive(String.valueOf(setting.getValue()));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void read(Setting<?> setting, JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return;
        }

        if (setting instanceof BoolSetting && element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean()) {
            ((BoolSetting) setting).setValue(element.getAsBoolean());
            return;
        }

        if (setting instanceof NumberSetting && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            ((NumberSetting) setting).setValue(element.getAsDouble());
            return;
        }

        if (setting instanceof ColorSetting && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            ((ColorSetting) setting).setValue(element.getAsInt());
            return;
        }

        if (setting instanceof BindSetting && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            ((BindSetting) setting).setValue(element.getAsInt());
            return;
        }

        if (setting instanceof ModeSetting<?> mode) {
            mode.setByName(element.getAsString());
            return;
        }

        if (setting instanceof MultiModeSetting) {
            MultiModeSetting multi = (MultiModeSetting) setting;
            List selected = new ArrayList();

            if (element.isJsonArray()) {
                for (JsonElement entry : element.getAsJsonArray()) {
                    addMatching(multi, selected, entry.getAsString());
                }
            } else if (element.isJsonPrimitive()) {
                addMatching(multi, selected, element.getAsString());
            }

            multi.setValue(selected);
            return;
        }

        if (setting instanceof StringSetting && element.isJsonPrimitive()) {
            ((StringSetting) setting).setValue(element.getAsString());
        }

        if (setting instanceof HotbarLayoutSetting && element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            int[] slots = new int[HotbarLayoutSetting.SLOT_COUNT];

            for (int i = 0; i < slots.length; i++) {
                int value = i < array.size() ? array.get(i).getAsInt() : -1;
                slots[i] = value;
            }

            ((HotbarLayoutSetting) setting).setValue(slots);
            return;
        }

        if (setting instanceof BedDefenseSetting) {
            ((BedDefenseSetting) setting).fromJson(element);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addMatching(MultiModeSetting multi, List selected, String name) {
        for (Object possible : multi.getValues()) {
            if (((Enum<?>) possible).name().equalsIgnoreCase(name)) {
                selected.add((Enum) possible);
                return;
            }
        }
    }

    public static JsonObject readObject(JsonElement element) {
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
    }
}