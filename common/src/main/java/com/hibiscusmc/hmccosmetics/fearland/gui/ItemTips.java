package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.TextWidth;
import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.tooltip.TooltipCard;
import br.fearland.paper.tooltip.Tooltips;

import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import br.fearland.core.rarity.Rarity;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * The tooltip of a cosmetic: the drawn tooltip of the API ({@link Tooltips}) with the sample of the cosmetic, its
 * rarity tag and the frame of the pack's {@code tooltip_style fearland:cosm_<rarity>}. It says one thing about the
 * player's state (the price, what they have, or how to get it; plus the rank a tag needs) and the instruction is what a click on the card really does.
 */
final class ItemTips implements Tips {

    private static final TextColor GREEN = TextColor.color(0x6EE07A);
    private static final TextColor RED = TextColor.color(0xFF7A7A);
    private static final TextColor GOLD = TextColor.color(0xFFD83D);
    private static final TextColor GRAY = TextColor.color(0xB9B2C8);
    /** The thumbnail sits this many px down, centered on the name and the tag beside it. */
    private static final int ICON_SHIFT = 2;
    /** Widest line of a description, so a sentence takes two short lines instead of one long one. */
    private static final int DESCRIPTION_PX = 180;
    private static final TooltipCard.Row GAP = new TooltipCard.Row(null, "", GRAY);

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
            icon = new TooltipCard.Glyph(samples.pieces(id).glyph(id, ICON_SHIFT, NamedTextColor.WHITE), samples.pieces(id).advance(id));
        }
        List<TooltipCard.Row> rows = rows(card, snap);
        if (!selected) rows.add(GAP); // room before the instruction
        return new TooltipCard(e.name(), TextColor.fromHexString(e.rarity().color()), icon,
                art.glyph(tag, 0, NamedTextColor.WHITE), rows,
                selected ? null : Texts.t("gui.dica-item.selecionar"));
    }

    static @NotNull List<TooltipCard.Row> rows(@NotNull Card card, @NotNull Snapshot snap) {
        CatalogEntry e = card.entry();
        OwnState state = card.state();
        List<TooltipCard.Row> rows = new ArrayList<>();
        if (!e.description().isBlank()) {
            for (String line : TextWidth.wrap(e.description(), DESCRIPTION_PX)) rows.add(new TooltipCard.Row(null, line, GRAY));
            rows.add(GAP);
        }
        String name = e.collection() == null ? null : snap.collections().get(e.collection());
        if (name != null) {
            rows.add(said("gui.dica-item.colecao", GRAY, name));
        }
        if (state == OwnState.LOCKED) {
            rows.add(locked(e, snap));
        } else if (state == OwnState.EQUIPPED) {
            rows.add(said("gui.estado.equipado", GREEN));
        } else if (state == OwnState.OWNED) {
            rows.add(said("gui.estado.adquirido", GREEN));
        }
        return rows;
    }

    /** The one line of a cosmetic that is not the player's: its price, or how it is obtained. */
    private static TooltipCard.Row locked(CatalogEntry e, Snapshot snap) {
        if (e.free()) return said("gui.dica-item.gratis", GREEN);
        if (Pages.vitrineOnly(snap, e)) return said("gui.dica-item.fora-da-rotacao", GRAY);
        if (e.sold()) {
            Component cash = DialogArt.ui().glyph("cash", 0, NamedTextColor.WHITE);
            long missing = e.price() - snap.balance();
            return missing > 0
                    ? new TooltipCard.Row(cash, Texts.t("gui.dica-item.preco-saldo", Format.number(e.price()), Format.number(missing)), RED)
                    : new TooltipCard.Row(cash, Format.number(e.price()), GOLD);
        }
        if (e.origin() == Origin.VIP) return said("gui.dica-item.vip", GRAY);
        if (e.origin() == Origin.CAIXA) return said("gui.origem.caixa", GRAY);
        if (e.rarity() == Rarity.EXCLUSIVA) return said("gui.dica-item.exclusivo", RED);
        return said(e.origin() == Origin.EVENTO ? "gui.dica-item.evento" : "gui.estado.bloqueado", GRAY);
    }

    private static TooltipCard.Row said(String key, TextColor color, Object... args) {
        return new TooltipCard.Row(null, Texts.t(key, args), color);
    }
}
