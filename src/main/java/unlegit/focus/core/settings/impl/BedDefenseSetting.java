package unlegit.focus.core.settings.impl;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import unlegit.focus.core.settings.Setting;
import unlegit.focus.modules.impl.player.beddefense.BedDefenseBlockType;
import unlegit.focus.modules.impl.player.beddefense.BedDefensePlacement;
import unlegit.focus.modules.impl.player.beddefense.BedDefensePreset;
import unlegit.focus.modules.impl.player.beddefense.BedDefensePresets;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class BedDefenseSetting extends Setting<List<BedDefensePreset>> {

    public BedDefenseSetting() {
        super("Defenses", BedDefensePresets.defaults(), () -> true);
    }

    @Override
    public void setValue(List<BedDefensePreset> value) {
        super.setValue(value == null ? BedDefensePresets.defaults() : List.copyOf(value));
    }

    @Override
    public void reset() {
        super.setValue(BedDefensePresets.defaults());
    }

    public boolean isNameAvailable(String name, UUID excludedId) {
        if (name == null || name.isBlank() || name.length() > 32) {
            return false;
        }
        for (BedDefensePreset preset : getValue()) {
            if (!preset.id.equals(excludedId) && preset.name.equalsIgnoreCase(name.trim())) {
                return false;
            }
        }
        return true;
    }

    public String uniqueName(String name) {
        String base = name.trim();
        if (isNameAvailable(base, null)) {
            return base;
        }
        for (int suffix = 2; ; suffix++) {
            String ending = " (" + suffix + ")";
            String candidate = base.substring(0, Math.min(base.length(), 32 - ending.length())) + ending;
            if (isNameAvailable(candidate, null)) {
                return candidate;
            }
        }
    }

    public boolean addRecordedPreset(String name, List<BedDefensePlacement> placements) {
        if (getValue().size() >= 64 || !isNameAvailable(name, null) || placements == null || placements.isEmpty()) {
            return false;
        }
        List<BedDefensePreset> copy = new ArrayList<>(getValue());
        copy.add(new BedDefensePreset(UUID.randomUUID(), null, name.trim(), true, placements));
        setValue(copy);
        return true;
    }

    public void toggle(UUID id) {
        List<BedDefensePreset> copy = new ArrayList<>(getValue());
        for (int i = 0; i < copy.size(); i++) {
            BedDefensePreset preset = copy.get(i);
            if (preset.id.equals(id)) {
                copy.set(i, new BedDefensePreset(preset.id, preset.builtinId,
                        preset.name, !preset.enabled, preset.placements));
                setValue(copy);
                return;
            }
        }
    }

    public void rename(UUID id, String name) {
        if (!isNameAvailable(name, id)) {
            return;
        }
        List<BedDefensePreset> copy = new ArrayList<>(getValue());
        for (int i = 0; i < copy.size(); i++) {
            BedDefensePreset preset = copy.get(i);
            if (preset.id.equals(id) && preset.builtinId == null) {
                copy.set(i, new BedDefensePreset(preset.id, null, name.trim(), preset.enabled, preset.placements));
                setValue(copy);
                return;
            }
        }
    }

    public void delete(UUID id) {
        List<BedDefensePreset> copy = new ArrayList<>(getValue());
        copy.removeIf(preset -> preset.id.equals(id) && preset.builtinId == null);
        setValue(copy);
    }

    public void move(int from, int to) {
        List<BedDefensePreset> copy = new ArrayList<>(getValue());
        if (from < 0 || to < 0 || from >= copy.size() || to >= copy.size() || from == to) {
            return;
        }
        copy.add(to, copy.remove(from));
        setValue(copy);
    }

    public JsonElement toJson() {
        JsonArray array = new JsonArray();
        for (BedDefensePreset preset : getValue()) {
            JsonObject object = new JsonObject();
            object.addProperty("enabled", preset.enabled);
            if (preset.builtinId != null) {
                object.addProperty("builtin", preset.builtinId);
            } else {
                object.addProperty("id", preset.id.toString());
                object.addProperty("name", preset.name);
                JsonArray placements = new JsonArray();
                for (BedDefensePlacement placement : preset.placements) {
                    JsonArray entry = new JsonArray();
                    entry.add(placement.x);
                    entry.add(placement.y);
                    entry.add(placement.z);
                    entry.add(placement.type.ordinal());
                    entry.add(placement.blockId);
                    placements.add(entry);
                }
                object.add("placements", placements);
            }
            array.add(object);
        }
        return array;
    }

    public void fromJson(JsonElement element) {
        if (element == null || !element.isJsonArray()) {
            return;
        }
        List<BedDefensePreset> result = new ArrayList<>();
        Set<String> builtins = new HashSet<>();
        Set<UUID> ids = new HashSet<>();
        for (JsonElement entry : element.getAsJsonArray()) {
            if (!entry.isJsonObject()) {
                continue;
            }
            JsonObject object = entry.getAsJsonObject();
            boolean enabled = !object.has("enabled") || object.get("enabled").getAsBoolean();
            try {
                BedDefensePreset preset;
                if (object.has("builtin")) {
                    String builtinId = object.get("builtin").getAsString();
                    BedDefensePreset builtin = null;
                    for (BedDefensePreset candidate : BedDefensePresets.PRESETS) {
                        if (candidate.builtinId.equals(builtinId)) {
                            builtin = candidate;
                            break;
                        }
                    }
                    if (builtin == null || !builtins.add(builtinId)) {
                        continue;
                    }
                    preset = new BedDefensePreset(builtin.id, builtin.builtinId, builtin.name, enabled, builtin.placements);
                } else {
                    UUID id = UUID.fromString(object.get("id").getAsString());
                    String name = object.get("name").getAsString();
                    JsonArray placementArray = object.getAsJsonArray("placements");
                    if (placementArray == null || placementArray.size() < 1 || placementArray.size() > 256) {
                        continue;
                    }
                    List<BedDefensePlacement> placements = new ArrayList<>();
                    Set<Long> positions = new HashSet<>();
                    boolean valid = true;
                    for (JsonElement placementElement : placementArray) {
                        JsonArray values = placementElement.getAsJsonArray();
                        if (values.size() < 5) {
                            valid = false;
                            break;
                        }
                        int x = values.get(0).getAsInt();
                        int y = values.get(1).getAsInt();
                        int z = values.get(2).getAsInt();
                        int type = values.get(3).getAsInt();
                        int blockId = values.get(4).getAsInt();
                        if (type < 0 || type >= BedDefenseBlockType.values().length) {
                            valid = false;
                            break;
                        }
                        long key = ((long) (x + 16) << 12) | ((long) (y + 16) << 6) | (z + 16);
                        if (!positions.add(key)) {
                            valid = false;
                            break;
                        }
                        placements.add(new BedDefensePlacement(x, y, z, BedDefenseBlockType.values()[type], blockId));
                    }
                    if (!valid) {
                        continue;
                    }
                    preset = new BedDefensePreset(id, null, name, enabled, placements);
                }
                if (ids.add(preset.id)) {
                    result.add(preset);
                }
            } catch (RuntimeException ignored) {
            }
        }
        for (BedDefensePreset preset : BedDefensePresets.PRESETS) {
            if (builtins.add(preset.builtinId)) {
                result.add(preset);
            }
        }
        setValue(result);
    }
}
