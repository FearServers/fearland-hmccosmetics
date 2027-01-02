package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.core.Services;
import br.fearland.paper.menu.ConfirmRequest;
import br.fearland.paper.menu.MenuService;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.PurchaseResult;
import com.hibiscusmc.hmccosmetics.fearland.service.CosmeticsService;
import java.time.Instant;
import java.util.List;
import java.util.logging.Level;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Buying a piece from a shop mannequin: the common confirmation menu, the same checks as the dialog Loja
 * ({@link Confirmations}) and the answer in the action bar.
 */
final class MannequinConfirm {

    private MannequinConfirm() {}

    static void ask(@NotNull Plugin plugin, @NotNull CosmeticsService service, @NotNull Player player, @NotNull CatalogEntry entry) {
        MenuService menus = Services.find(MenuService.class).orElse(null);
        if (menus == null) return;
        long price = entry.price();
        long balance = service.balance(player);
        long missing = price - balance;
        String url = Pages.cashUrl();
        SampleArt art = SampleArt.bundled();
        String thumb = art.thumbId(entry.id());
        Component picture = art.pieces(thumb).glyph(thumb);
        String sheet = picture.font().value().endsWith("_2") ? "samples_2" : "samples";

        List<Component> lines = List.of(
            Component.text(ConfirmRequest.CASH + " " + Format.number(price), TextColor.color(0xfed44f)),
            missing > 0
                ? Component.text(Texts.t("gui.manequim.faltam", Format.number(missing)), TextColor.color(0xfc564c))
                : Component.text(Texts.t("gui.manequim.fica", Format.number(-missing)), TextColor.color(0x848c94)));
        ConfirmRequest request = ConfirmRequest.of(Component.text(Texts.t("gui.acao.comprar")), lines,
                p -> {
                    if (missing <= 0) buy(plugin, service, p, entry, price);
                    else if (url != null) p.sendMessage(Component.text(Texts.t("gui.manequim.loja", url), NamedTextColor.AQUA)
                        .decorate(TextDecoration.UNDERLINED).clickEvent(ClickEvent.openUrl(url)));
                }, p -> {})
            .withName(Component.text(entry.name(), TextColor.fromHexString(entry.rarity().color())))
            .withImage(picture.font(Key.key("fearland", "menu_confirmacao/" + sheet)), SampleArt.THUMB_W)
            .withCancel(Texts.t("gui.acao.voltar"));
        if (missing > 0) {
            request = url != null
                ? request.withConfirm(Texts.t("gui.acao.comprar-cash"), ConfirmRequest.Tone.LINK)
                : request.withConfirm(Texts.t("gui.manequim.sem-saldo"), ConfirmRequest.Tone.BLOCKED);
        } else {
            request = request.withConfirm(Texts.t("gui.acao.comprar"), ConfirmRequest.Tone.CONFIRM);
        }
        menus.openConfirm(player, request);
    }

    private static void buy(Plugin plugin, CosmeticsService service, Player player, CatalogEntry entry, long price) {
        String refusal = Confirmations.refusal(service, player, Confirm.buy(entry.id(), entry.name(), price), Instant.now());
        if (refusal != null) {
            bar(player, refusal, NamedTextColor.RED);
            return;
        }
        service.buy(player, entry.id()).whenComplete((result, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (error != null) {
                plugin.getLogger().log(Level.WARNING, "cosmetics action failed", error);
                bar(player, Texts.t("gui.erro.generico"), NamedTextColor.RED);
                return;
            }
            switch (result) {
                case SUCCESS -> {
                    bar(player, Texts.t("gui.manequim.seu", entry.name()), NamedTextColor.GREEN);
                    player.playSound(Sound.sound(Key.key("entity.player.levelup"), Sound.Source.MASTER, 0.7f, 1.4f));
                }
                case ALREADY_OWNED -> bar(player, Texts.t("gui.aviso.ja-tem", entry.name()), NamedTextColor.RED);
                case INSUFFICIENT_FUNDS -> bar(player, Texts.t("gui.aviso.saldo"), NamedTextColor.RED);
                case NOT_FOR_SALE -> bar(player, Texts.t("gui.aviso.nao-vende", entry.name()), NamedTextColor.RED);
                case IN_PROGRESS -> bar(player, Texts.t("gui.aviso.em-andamento"), NamedTextColor.RED);
                case ECONOMY_UNAVAILABLE -> bar(player, Texts.t("gui.aviso.economia"), NamedTextColor.RED);
                case FAILED -> bar(player, Texts.t("gui.aviso.falhou"), NamedTextColor.RED);
                case UNCERTAIN -> {
                    // money may have left: the reference must stay readable, so it also goes to the chat
                    bar(player, Texts.t("gui.aviso.incerto"), NamedTextColor.RED);
                    player.sendMessage(Component.text(Texts.t("gui.aviso.incerto-chat",
                        PurchaseResult.reference(player.getUniqueId(), entry.id())), NamedTextColor.RED));
                }
            }
        }));
    }

    private static void bar(Player player, String text, NamedTextColor colour) {
        player.sendActionBar(Component.text(text, colour));
    }
}
