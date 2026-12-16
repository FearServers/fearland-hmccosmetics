package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.tooltip.TooltipCard;
import br.fearland.paper.tooltip.Tooltips;
import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.Rarity;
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
        return rows.stream().map(r -> r.label() + (r.value() == null ? "" : r.value())).collect(Collectors.joining(" / "));
    }

    private CatalogEntry entry(String id) {
        return fake.entry(id).orElseThrow();
    }

    @Test
    void whatIsAlreadyYoursHasNoPriceAndNoWayToObtain() {
        Card owned = new Card(entry("acessorios_0"), OwnState.OWNED);
        assertEquals(Texts.t("gui.estado.adquirido"), said(ItemTips.rows(owned, snap())));
        Card worn = new Card(entry("acessorios_0"), OwnState.EQUIPPED);
        assertEquals(Texts.t("gui.estado.equipado"), said(ItemTips.rows(worn, snap())));
    }

    @Test
    void accessWithoutOwningIsNeverSaid() {
        String text = said(ItemTips.rows(new Card(entry("acessorios_0"), OwnState.ACCESS), snap()));
        assertFalse(text.contains("Acesso"), text);
    }

    @Test
    void aLockedOneThatIsSoldShowsItsPriceAndTheMissingCash() {
        CatalogEntry e = entry("acessorios_0");
        assertTrue(e.sold());
        fake.balance = e.price() - 1;
        String text = said(ItemTips.rows(new Card(e, OwnState.LOCKED), snap()));
        assertTrue(text.contains(Format.number(e.price()) + " Cash"), text);
        assertTrue(text.contains(Texts.t("gui.dica-item.saldo", "1")), text);
        fake.balance = e.price();
        assertFalse(said(ItemTips.rows(new Card(e, OwnState.LOCKED), snap())).contains("Saldo"));
    }

    @Test
    void theInstructionIsThereOnlyWhenTheClickSelectsAnotherCard() {
        Card card = new Card(entry("acessorios_0"), OwnState.LOCKED);
        assertEquals(Texts.t("gui.dica-item.selecionar"), tips.card(card, snap(), false).action());
        assertNull(tips.card(card, snap(), true).action());
    }

    @Test
    void everyCategoryAndRarityHasItsWordAndItsTag() {
        for (Category c : Category.values()) {
            assertTrue(Texts.has("gui.dica-item.categoria." + c.id()), c.id());
        }
        for (Rarity r : Rarity.values()) assertTrue(GuiArt.bundled().has("v2_etq_" + r.id()), r.id());
        TooltipCard card = tips.card(new Card(entry("acessorios_0"), OwnState.LOCKED), snap(), false);
        assertNotNull(card.tag());
        assertTrue(Tooltips.lines(card).size() >= 5);
    }
}
