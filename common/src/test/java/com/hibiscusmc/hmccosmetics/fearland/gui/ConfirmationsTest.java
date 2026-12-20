package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.PresetView;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CDR-16: what the player confirms must still be true at the click, or nothing runs. */
class ConfirmationsTest {

    private static final Instant NOW = Instant.parse("2026-12-05T12:00:00Z");

    private static String refusal(FakeCosmetics f, Confirm c) {
        return Confirmations.refusal(f, null, c, NOW);
    }

    private static Confirm buy(FakeCosmetics f, String id) {
        CatalogEntry e = f.entry(id).orElseThrow();
        return Confirm.buy(id, e.name(), e.price());
    }

    @Test
    void buyPassesWhenNothingChanged() {
        FakeCosmetics f = new FakeCosmetics(14);
        assertNull(refusal(f, buy(f, "acessorios_0")));
    }

    @Test
    void buyRefusedWhenAlreadyOwned() {
        FakeCosmetics f = new FakeCosmetics(14);
        Confirm c = buy(f, "acessorios_0");
        f.states.put("acessorios_0", OwnState.OWNED);
        assertEquals(Texts.t("gui.aviso.ja-tem", f.entry("acessorios_0").orElseThrow().name()), refusal(f, c));
    }

    @Test
    void buyRefusedWhenBalanceDropped() {
        FakeCosmetics f = new FakeCosmetics(14);
        Confirm c = buy(f, "acessorios_0");
        f.balance = 499;
        assertEquals(Texts.t("gui.aviso.saldo"), refusal(f, c));
    }

    @Test
    void buyRefusedWhenThePriceChanged() {
        FakeCosmetics f = new FakeCosmetics(14);
        CatalogEntry e = f.entry("acessorios_0").orElseThrow();
        Confirm c = Confirm.buy(e.id(), e.name(), e.price() - 100); // the question showed an older price
        assertEquals(Texts.t("gui.aviso.preco-mudou"), refusal(f, c));
    }

    @Test
    void buyRefusedWhenTheRotationEnded() {
        FakeCosmetics f = new FakeCosmetics(14);
        Confirm c = buy(f, "acessorios_9"); // vitrine only, not in the current selection
        assertTrue(f.entry("acessorios_9").orElseThrow().sold());
        assertNotNull(refusal(f, c));
        assertEquals(Texts.t("gui.aviso.rotacao-acabou", f.entry("acessorios_9").orElseThrow().name()), refusal(f, c));
    }

    @Test
    void buyRefusedForAnUnknownOrUnsoldCosmetic() {
        FakeCosmetics f = new FakeCosmetics(14);
        assertEquals(Texts.t("gui.aviso.desconhecido"), refusal(f, Confirm.buy("nao_existe", "?", 1)));
        // acessorios_6 is an event cosmetic: never sold
        assertEquals(Texts.t("gui.aviso.nao-vende", f.entry("acessorios_6").orElseThrow().name()),
                refusal(f, Confirm.buy("acessorios_6", "x", 0)));
    }

    @Test
    void unlockPassesThenRefusesAfterChanges() {
        FakeCosmetics f = new FakeCosmetics(2);
        assertNull(refusal(f, Confirm.unlock(3, 5000)));
        assertEquals(Texts.t("gui.aviso.preco-mudou"), refusal(f, Confirm.unlock(3, 4000)));
        f.balance = 4999;
        assertEquals(Texts.t("gui.aviso.saldo"), refusal(f, Confirm.unlock(3, 5000)));
        f.balance = 9999;
        f.presets.set(2, new PresetView(3, "Preset 3", false, true, 5000, List.of()));
        assertEquals(Texts.t("gui.aviso.preset-ja"), refusal(f, Confirm.unlock(3, 5000)));
        assertEquals(Texts.t("gui.aviso.preset-nao-vende"), refusal(f, Confirm.unlock(9, 5000)));
    }

    @Test
    void updateNeedsAnUnlockedSlot() {
        FakeCosmetics f = new FakeCosmetics(2);
        assertNull(refusal(f, Confirm.update(1)));
        assertEquals(Texts.t("gui.aviso.preset-bloqueado"), refusal(f, Confirm.update(4)));
    }

    @Test
    void anAnswerClearsTheQuestionAndNavigationDropsIt() {
        GuiState asking = GuiState.of(GuiState.Tab.LOJA).withConfirm(Confirm.update(1));
        assertNotNull(asking.confirm());
        assertNull(asking.withTab(GuiState.Tab.TOP).confirm());
        assertNull(asking.withCategory(Category.AURAS).confirm());
        assertNull(asking.withConfirm(null).confirm());
        assertNull(asking.withNotice(new GuiState.Notice("x", true)).confirm());
    }
}
