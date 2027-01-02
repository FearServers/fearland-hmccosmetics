package com.hibiscusmc.hmccosmetics.fearland.mannequin;

import java.util.SortedMap;
import java.util.TreeMap;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;

/** {@code manequins.yml}: where each mannequin stands and what it shows. */
public record MannequinConfig(@NotNull String world, @NotNull SortedMap<Integer, Slot> slots) {

    /** {@code y} is the floor under the feet. */
    public record Slot(double x, double y, double z, float yaw, @NotNull String source) {}

    public static @NotNull MannequinConfig read(@NotNull YamlConfiguration yaml) {
        SortedMap<Integer, Slot> slots = new TreeMap<>();
        ConfigurationSection section = yaml.getConfigurationSection("manequins");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection slot = section.getConfigurationSection(key);
                if (!key.matches("[1-9][0-9]?") || slot == null || !slot.isSet("x") || !slot.isSet("y") || !slot.isSet("z")) continue;
                slots.put(Integer.parseInt(key), new Slot(slot.getDouble("x"), slot.getDouble("y"), slot.getDouble("z"),
                    (float) slot.getDouble("yaw"), slot.getString("mostra", "vitrine:1")));
            }
        }
        return new MannequinConfig(yaml.getString("mundo", "lobby"), slots);
    }

    public @NotNull MannequinConfig with(int number, @NotNull Slot slot) {
        SortedMap<Integer, Slot> next = new TreeMap<>(slots);
        next.put(number, slot);
        return new MannequinConfig(world, next);
    }

    public @NotNull String write() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("mundo", world);
        slots.forEach((number, slot) -> {
            String path = "manequins." + number + ".";
            yaml.set(path + "x", slot.x());
            yaml.set(path + "y", slot.y());
            yaml.set(path + "z", slot.z());
            yaml.set(path + "yaw", (double) slot.yaw());
            yaml.set(path + "mostra", slot.source());
        });
        return yaml.saveToString();
    }
}
