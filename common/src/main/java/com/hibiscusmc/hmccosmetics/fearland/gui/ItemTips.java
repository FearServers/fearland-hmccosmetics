package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.tooltip.TooltipCard;
import br.fearland.paper.tooltip.TooltipCard.Mark;
import br.fearland.paper.tooltip.Tooltips;

import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.Rarity;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * The tooltip of a cosmetic: the drawn tooltip of the API ({@link Tooltips}) with the sample of the cosmetic, its
 * rarity tag and the frame of the pack's {@code tooltip_style fearland:cosm_<rarity>}. It says only what matters for the
 * player's state (no price for what they own) and the instruction is what a click on the card really does.
 */
final class ItemTips implements Tips {

    private static final TextColor GREEN = TextColor.color(0x6EE07A);
    private static final TextColor RED = TextColor.color(0xFF7A7A);
    private static final TextColor GOLD = TextColor.color(0xFFD83D);
    private static final TextColor GRAY = TextColor.color(0xB9B2C8);
    private static final TextColor WHITE = TextColor.color(0xFFFFFF);
    /** The thumbnail sits this many px down, centered on the name and the tag beside it. */
    private static final int ICON_SHIFT = 2;

    private final SampleArt samples;
    private final DialogArt art;

    ItemTips(@NotNull SampleArt samples, @NotNull DialogArt art) {
        this.samples = samples;
        this.art = art;
    }

    @Override
    public @NotNull HoverEvent<?> entry(@NotNull Card card, @NotNull Snapshot snap, boolean selected) {
        NamespacedKey style = new NamespacedKey("fearland", "cosm_" + card.entry().rarity().id());
        return Tooltips.hover(card(card, snap, selected), style);
    }

    @NotNull TooltipCard card(@NotNull Card card, @NotNull Snapshot snap, boolean selected) {
        CatalogEntry e = card.entry();
        String tag = "v2_etq_" + e.rarity().id();
        TooltipCard.Glyph icon = null;
        if (e.physical() && samples.has("thumb_" + e.id())) {
            String id = samples.thumbId(e.id());
            icon = new TooltipCard.Glyph(samples.pieces().glyph(id, ICON_SHIFT, NamedTextColor.WHITE), samples.pieces().advance(id));
        }
        return new TooltipCard(e.name(), TextColor.color(e.rarity().color()), icon,
                new TooltipCard.Glyph(art.glyph(tag, 0, NamedTextColor.WHITE), art.advance(tag)),
                Texts.t("gui.dica-item.categoria." + e.category().id()), e.description(), rows(card, snap),
                selected ? null : Texts.t("gui.dica-item.selecionar"));
    }

    static @NotNull List<TooltipCard.Row> rows(@NotNull Card card, @NotNull Snapshot snap) {
        CatalogEntry e = card.entry();
        OwnState state = card.state();
        boolean owned = state == OwnState.OWNED || state == OwnState.EQUIPPED;
        boolean locked = state == OwnState.LOCKED;
        List<TooltipCard.Row> rows = new ArrayList<>();
        if (!owned) rows.add(new TooltipCard.Row(Mark.SHOP, Texts.t("gui.dica-item.obtencao") + " ", e.origin().title(), WHITE));
        if (state == OwnState.EQUIPPED) rows.add(said(Mark.OK, "gui.estado.equipado", GREEN));
        if (state == OwnState.OWNED) rows.add(said(Mark.OK, "gui.estado.adquirido", GREEN));
        if (locked) {
            if (e.free()) {
                rows.add(said(Mark.OK, "gui.dica-item.gratis", GREEN));
            } else if (Pages.vitrineOnly(snap, e)) {
                rows.add(said(Mark.LOCK, "gui.dica-item.fora-da-rotacao", GRAY));
            } else if (e.sold()) {
                rows.add(new TooltipCard.Row(Mark.CASH, Texts.t("gui.loja.preco") + ": ",
                        Format.number(e.price()) + " " + Texts.t("gui.dica-item.moeda"), GOLD));
                if (snap.balance() < e.price()) {
                    rows.add(new TooltipCard.Row(Mark.LOCK,
                            Texts.t("gui.dica-item.saldo", Format.number(e.price() - snap.balance())), null, RED));
                }
            } else if (e.rarity() == Rarity.EXCLUSIVA) {
                rows.add(said(Mark.LOCK, "gui.dica-item.exclusivo", RED));
            } else {
                rows.add(said(Mark.LOCK, e.origin() == Origin.EVENTO ? "gui.dica-item.evento" : "gui.estado.bloqueado", GRAY));
            }
        }
        if (e.category() == Category.TAG_ULTRA && !snap.ultra()) rows.add(said(Mark.LOCK, "gui.motivo.requer-ultra", RED));
        return rows;
    }

    private static TooltipCard.Row said(Mark mark, String key, TextColor color) {
        return new TooltipCard.Row(mark, Texts.t(key), null, color);
    }
}
