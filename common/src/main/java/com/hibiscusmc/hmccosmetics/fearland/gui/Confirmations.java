package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.PresetView;
import com.hibiscusmc.hmccosmetics.fearland.service.CosmeticsService;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.Optional;

/**
 * The check at the click of "Confirmar": what the player was shown must still be true. Only the answer to the
 * question is decided here; the charge itself stays in the service (one purchase at a time, charged once).
 */
final class Confirmations {

    private Confirmations() {}

    /** The text to tell the player when the confirmation can no longer run, or null when it may go on. */
    static @Nullable String refusal(@NotNull CosmeticsService svc, @NotNull Player player, @NotNull Confirm c, @NotNull Instant now) {
        return switch (c.kind()) {
            case BUY -> buy(svc, player, c, now);
            case UNLOCK -> unlock(svc, player, c);
            case UPDATE -> update(svc, player, c);
            case UNEQUIP_ALL -> svc.equippedEntries(player).isEmpty() ? Texts.t("gui.aviso.nada-equipado") : null;
        };
    }

    private static @Nullable String buy(CosmeticsService svc, Player player, Confirm c, Instant now) {
        Optional<CatalogEntry> found = svc.entry(c.id());
        if (found.isEmpty()) return Texts.t("gui.aviso.desconhecido");
        CatalogEntry e = found.get();
        if (svc.state(player, e.id()) != OwnState.LOCKED) return Texts.t("gui.aviso.ja-tem", e.name());
        if (!e.sold()) return Texts.t("gui.aviso.nao-vende", e.name());
        if (e.origin() == Origin.VITRINE && !svc.showcase(now).products().contains(e.id())) {
            return Texts.t("gui.aviso.rotacao-acabou", e.name());
        }
        if (e.price() != c.price()) return Texts.t("gui.aviso.preco-mudou");
        if (svc.balance(player) < e.price()) return Texts.t("gui.aviso.saldo");
        return null;
    }

    private static @Nullable String unlock(CosmeticsService svc, Player player, Confirm c) {
        PresetView v = preset(svc, player, c.slot());
        if (v == null) return Texts.t("gui.aviso.preset-nao-vende");
        if (v.unlocked()) return Texts.t("gui.aviso.preset-ja");
        if (v.price() < 0) return Texts.t("gui.aviso.preset-nao-vende");
        if (v.price() != c.price()) return Texts.t("gui.aviso.preco-mudou");
        if (svc.balance(player) < v.price()) return Texts.t("gui.aviso.saldo");
        return null;
    }

    private static @Nullable String update(CosmeticsService svc, Player player, Confirm c) {
        PresetView v = preset(svc, player, c.slot());
        return v == null || !v.unlocked() ? Texts.t("gui.aviso.preset-bloqueado") : null;
    }

    private static @Nullable PresetView preset(CosmeticsService svc, Player player, int slot) {
        for (PresetView v : svc.presets(player)) if (v.slot() == slot) return v;
        return null;
    }
}
