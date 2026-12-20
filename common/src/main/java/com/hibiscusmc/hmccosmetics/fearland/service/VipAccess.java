package com.hibiscusmc.hmccosmetics.fearland.service;

import br.fearland.vip.paper.service.VipInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * What the cosmetics ask the VIP plugin, and the answer on a server where it registered no {@link VipInfo}. The VIP
 * plugin is the only one that writes the rank system: choosing an Ultra tag is a request to it.
 */
public final class VipAccess {

    private VipAccess() {
    }

    /** Active Ultra VIP; without the VIP plugin, the configured permission decides. */
    public static boolean ultra(@NotNull Optional<VipInfo> vip, @NotNull UUID player, @NotNull BooleanSupplier permission) {
        return vip.map(info -> info.activeRank(player).map("ultra"::equalsIgnoreCase).orElse(false))
            .orElseGet(permission::getAsBoolean);
    }

    /**
     * The player is in the rank group, by its permission or because it is the active VIP. Which ranks a group also
     * unlocks is the ladder's job ({@code tag-ladders}), not this one's.
     */
    public static boolean inGroup(@NotNull Optional<VipInfo> vip, @NotNull UUID player, @NotNull String group,
                                  @NotNull BooleanSupplier permission) {
        return permission.getAsBoolean()
            || vip.flatMap(info -> info.activeRank(player)).map(group::equalsIgnoreCase).orElse(false);
    }

    /**
     * Asks the VIP plugin to show {@code tag} (null: the default one). A failure is logged and changes nothing here:
     * the cosmetic stays equipped. Server thread.
     */
    public static void select(@NotNull Optional<VipInfo> vip, @NotNull UUID player, @Nullable String tag,
                              @NotNull Logger log) {
        if (vip.isEmpty()) return;
        try {
            vip.get().selectTag(player, tag).whenComplete((accepted, error) -> {
                if (error != null) {
                    log.log(Level.WARNING, "Could not send the VIP tag " + tag + " of " + player, error);
                } else if (!accepted && tag != null) { // clearing is refused to who has no Ultra: nothing to report
                    log.warning("The VIP plugin refused the tag " + tag + " of " + player);
                }
            });
        } catch (RuntimeException e) {
            log.log(Level.WARNING, "Could not send the VIP tag " + tag + " of " + player, e);
        }
    }
}
