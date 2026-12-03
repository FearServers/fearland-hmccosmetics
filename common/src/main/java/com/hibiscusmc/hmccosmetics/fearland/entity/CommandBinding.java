package com.hibiscusmc.hmccosmetics.fearland.entity;

import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

/** Binds an executor to a command declared in plugin.yml (build.gradle.kts bukkit.commands). */
public final class CommandBinding {

    private CommandBinding() {
    }

    public static <T extends CommandExecutor & TabCompleter> void bind(@NotNull JavaPlugin plugin, @NotNull String name, @NotNull T handler) {
        PluginCommand command = plugin.getCommand(name);
        if (command == null) {
            plugin.getLogger().warning("Command /" + name + " is not declared in plugin.yml");
            return;
        }
        command.setExecutor(handler);
        command.setTabCompleter(handler);
    }
}
