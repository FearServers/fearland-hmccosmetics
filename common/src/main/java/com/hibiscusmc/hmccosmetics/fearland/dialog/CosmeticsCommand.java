package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.fearland.Category;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** {@code /cosmeticos [categoria]}: opens the dialog (permission hmccosmetics.cmd.dialog, declared with the command). */
final class CosmeticsCommand implements CommandExecutor, TabCompleter {

    private final CosmeticsDialog dialog;

    CosmeticsCommand(@NotNull CosmeticsDialog dialog) {
        this.dialog = dialog;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                             @NotNull String @NotNull [] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can open the cosmetics dialog.");
            return true;
        }
        dialog.open(player, args.length == 0 ? null : String.join(" ", args));
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
                                      @NotNull String @NotNull [] args) {
        List<String> out = new ArrayList<>();
        if (args.length != 1) return out;
        String typed = args[0].toLowerCase(Locale.ROOT);
        for (Category category : Category.values()) {
            if (FearlandSettings.get().enabled(category) && category.id().startsWith(typed)) out.add(category.id());
        }
        return out;
    }
}
