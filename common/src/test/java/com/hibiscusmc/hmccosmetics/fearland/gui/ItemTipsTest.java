package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.tooltip.TooltipCard;
import br.fearland.paper.tooltip.Tooltips;
import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import br.fearland.core.rarity.Rarity;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the drawn tooltip of a cosmetic says in each state of the player. */
class ItemTipsTest {

    private final ItemTips tips = new ItemTips(SampleArt.bundled(), GuiArt.bundled());
    private final FakeCosmetics fake = new FakeCosmetics(14);

    private Snapshot snap() {
        return Snapshot.collect(fake, null, GuiState.of(GuiState.Tab.COLECAO), Instant.parse("2026-12-05T12:00:00Z"));
    }

    private static String said(List<TooltipCard.Row> rows) {
        return rows.stream().map(TooltipCard.Row::text).collect(Collectors.joining(" / "));
    }

    private CatalogEntry entry(String id) {
        return fake.entry(id).orElseThrow();
    }

    private static String state(List<TooltipCard.Row> rows) {
        return rows.stream().map(TooltipCard.Row::text)
                .filter(t -> t.equals(Texts.t("gui.estado.adquirido")) || t.equals(Texts.t("gui.estado.equipado")))
                .collect(Collectors.joining(" / "));
    }

    @Test
    void everyCardShowsItsDescriptionAndCollectionAsLore() {
        CatalogEntry e = new CatalogEntry("coroa_rei", com.hibiscusmc.hmccosmetics.fearland.model.Category.CHAPEU,
                "Coroa do Rei", Rarity.LENDARIA, 3000, com.hibiscusmc.hmccosmetics.fearland.model.Origin.LOJA,
                "Uma coroa.", "real");
        Snapshot snap = snap();
        snap.collections().put("real", "Real");
        String text = said(ItemTips.rows(new Card(e, OwnState.OWNED), snap));
        assertTrue(text.contains("Uma coroa."), text);
        assertTrue(text.contains(Texts.t("gui.dica-item.colecao", "Real")), text);
    }

    @Test
    void aLongDescriptionTakesShortLinesAndASpaceAfterIt() {
        CatalogEntry e = new CatalogEntry("coroa_rei", com.hibiscusmc.hmccosmetics.fearland.model.Category.CHAPEU,
                "Coroa do Rei", Rarity.LENDARIA, 3000, com.hibiscusmc.hmccosmetics.fearland.model.Origin.LOJA,
                "Uma coroa dourada com rubis e veludo vermelho, feita para reinar.", null);
        List<String> rows = ItemTips.rows(new Card(e, OwnState.OWNED), snap()).stream().map(TooltipCard.Row::text).toList();
        assertEquals(e.description(), String.join(" ", rows.subList(0, 2)));
        assertEquals("", rows.get(2), rows.toString());
    }

    @Test
    void whatIsAlreadyYoursHasNoPriceAndNoWayToObtain() {
        Card owned = new Card(entry("chapeu_0"), OwnState.OWNED);
        assertEquals(Texts.t("gui.estado.adquirido"), state(ItemTips.rows(owned, snap())));
        Card worn = new Card(entry("chapeu_0"), OwnState.EQUIPPED);
        assertEquals(Texts.t("gui.estado.equipado"), state(ItemTips.rows(worn, snap())));
    }

    @Test
    void accessWithoutOwningIsNeverSaid() {
        String text = said(ItemTips.rows(new Card(entry("chapeu_0"), OwnState.ACCESS), snap()));
        assertFalse(text.contains("Acesso"), text);
    }

    @Test
    void aLockedOneThatIsSoldShowsItsPriceAndTheMissingCash() {
        CatalogEntry e = entry("chapeu_0");
        assertTrue(e.sold());
        fake.balance = e.price() - 1;
        List<TooltipCard.Row> rows = ItemTips.rows(new Card(e, OwnState.LOCKED), snap());
        TooltipCard.Row price = rows.stream().filter(r -> r.mark() != null).findFirst().orElseThrow();
        assertEquals(Texts.t("gui.dica-item.preco-saldo", Format.number(e.price()), "1"), price.text());
        fake.balance = e.price();
        TooltipCard.Row full = ItemTips.rows(new Card(e, OwnState.LOCKED), snap()).stream()
                .filter(r -> r.mark() != null).findFirst().orElseThrow();
        assertEquals(Format.number(e.price()), full.text());
    }

    @Test
    void theInstructionIsThereOnlyWhenTheClickSelectsAnotherCard() {
        Card card = new Card(entry("chapeu_0"), OwnState.LOCKED);
        assertEquals(Texts.t("gui.dica-item.selecionar"), tips.card(card, snap(), false).action());
        assertNull(tips.card(card, snap(), true).action());
    }

    @Test
    void everyRarityHasItsTag() {
        for (Rarity r : Rarity.values()) assertTrue(GuiArt.bundled().has("v2_etq_" + r.id()), r.id());
        TooltipCard card = tips.card(new Card(entry("chapeu_0"), OwnState.LOCKED), snap(), false);
        assertNotNull(card.tag());
        assertTrue(Tooltips.lines(card).size() >= 5);
    }
}
