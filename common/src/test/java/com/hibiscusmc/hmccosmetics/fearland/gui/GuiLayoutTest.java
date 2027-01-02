package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.dialog.Sheet;

import com.hibiscusmc.hmccosmetics.fearland.gui.GuiState.Tab;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The look of the dialog without a server: every state of every page fits the 590 x 297 body (640x360 GUI px)
 * ({@code problems()} empty: no overlap, no line past the width, the body budget), draws only real pieces, and puts a
 * click area only where something can be pressed.
 */
class GuiLayoutTest {

    private static final DialogArt ART = GuiArt.bundled();
    private static final SampleArt SAMPLES = SampleArt.bundled();
    private static final Instant NOW = Instant.parse("2026-12-05T12:00:00Z");
    // the 590-px pages; Meu visual and Loja have the 380-px header (VisualPageTest)
    private static final List<Tab> OLD_TABS = List.of(Tab.PRESETS);

    private static Sheet draw(FakeCosmetics fake, GuiState state) {
        Snapshot snap = Snapshot.collect(fake, null, state, NOW);
        Sheet sheet = Pages.sheet(ART, state);
        Pages.draw(new Painter(sheet, SAMPLES, Tips.PLAIN, Actions.NONE, snap, state, UUID.randomUUID()));
        return sheet;
    }

    private static void assertSound(Sheet sheet, String what) {
        assertEquals(List.of(), sheet.problems(), what);
        // the real client wraps a line whose running width passes the body width (an extra row, and a scrollbar at 1280x720)
        assertTrue(sheet.lineEnds().stream().allMatch(e -> e <= Pages.W), what + " line ends " + sheet.lineEnds());
        sheet.build(); // the spaces and glyphs all exist
    }

    private static Set<String> ids(Sheet sheet) {
        return sheet.placed().stream().map(Sheet.Placed::id).collect(Collectors.toSet());
    }

    private static String plain(Sheet sheet) {
        StringBuilder b = new StringBuilder();
        for (Painter.Seg s : Painter.flatten(sheet.build())) b.append(s.text());
        return b.toString();
    }

    private static FakeCosmetics withProducts(int n) {
        FakeCosmetics fake = new FakeCosmetics(14);
        List<String> ids = new ArrayList<>();
        for (Category c : Category.values()) for (CatalogEntry e : fake.catalog.get(c)) if (ids.size() < n) ids.add(e.id());
        fake.showcase = new Showcase(4, fake.showcase.start(), fake.showcase.end(), ids);
        return fake;
    }

    // ---- frame

    @Test
    void theArtIsShiftedAndTheTabsComeInOrder() {
        assertTrue(ART.shifted());
        assertEquals(List.of(Tab.VISUAL, Tab.LOJA, Tab.COLECAO, Tab.PRESETS), List.of(Tab.values()));
        assertEquals(590, Pages.W);
        assertEquals(33, Pages.LINES);
        Sheet shop = draw(new FakeCosmetics(14), GuiState.of(Tab.LOJA));
        for (Tab t : List.of(Tab.VISUAL, Tab.LOJA, Tab.COLECAO)) assertTrue(plain(shop).contains(t.title()), t.id());
        assertFalse(plain(shop).contains(Tab.PRESETS.title()), "opened by its command only");
    }

    // ---- navigation (CDR-18)

    @Test
    void theBalanceNeverTouchesTheTabsWhateverItsSize() {
        for (long balance : new long[]{0, 999, 12_345, 99_999, 100_000, 6_767_673_767L, Long.MAX_VALUE}) {
            for (Tab open : OLD_TABS) {
                FakeCosmetics fake = new FakeCosmetics(14);
                fake.balance = balance;
                Sheet sheet = draw(fake, GuiState.of(open));
                assertSound(sheet, balance + " on " + open);
                // the balance box of the API (its "sd" plate) starts after the last tab ends
                int balanceX = sheet.placed().stream().filter(pl -> pl.id().startsWith("sd")).mapToInt(Sheet.Placed::x).min().orElseThrow();
                assertTrue(balanceX >= tabsEnd() + 3, balance + ": balance at " + balanceX + ", tabs end at " + tabsEnd());
            }
        }
        // the full value is the tooltip of the balance, the tab text is the game's own size (never shrunk)
        FakeCosmetics rich = new FakeCosmetics(14);
        rich.balance = 6_767_673_767L;
        assertTrue(Pages.balanceTip(Snapshot.collect(rich, null, GuiState.of(Tab.LOJA), NOW)).contains("6.767.673.767"));
    }

    /** Where the tab row of the wide pages ends. */
    private static int tabsEnd() {
        int x = Pages.TABS_X;
        for (Tab t : Tab.values()) x += Pages.tabWidth(t) + Pages.TAB_GAP;
        return x - Pages.TAB_GAP;
    }

    @Test
    void everyTabHasTheWidthOfItsText() {
        for (Tab t : Tab.values()) {
            assertEquals(24 + br.fearland.paper.dialog.TextWidth.visible(t.title(), false), Pages.tabWidth(t));
        }
        assertTrue(tabsEnd() < Pages.RIGHT - 200, "the tabs leave the right side to the balance: " + tabsEnd());
    }

    /** Every kind of page: tabs, pages of each, detail, confirmation and empty ones. */
    private static List<Sheet> everyPage() {
        FakeCosmetics fake = new FakeCosmetics(14);
        List<Sheet> out = new ArrayList<>();
        for (Tab t : Tab.values()) out.add(draw(fake, GuiState.of(t)));
        for (int n : new int[]{0, 13}) out.add(draw(withProducts(n), GuiState.of(Tab.LOJA)));
        out.add(draw(fake, GuiState.of(Tab.LOJA).withDetail("coroa_rei")));
        out.add(draw(fake, GuiState.of(Tab.LOJA).withConfirm(Confirm.update(1))));
        return out;
    }

    @Test
    void everythingStaysInsideTheBody() {
        int bottom = Pages.LINES * 9;
        for (Sheet sheet : everyPage()) {
            assertSound(sheet, "page");
            for (Sheet.Area a : sheet.areas()) {
                assertTrue(a.x() >= 0 && a.x() + a.width() <= Pages.W - 1 && a.line() >= 0 && a.line() * 9 + 9 <= bottom, "area " + a);
            }
            for (Sheet.Placed pl : sheet.placed()) {
                if (!ART.has(pl.id())) continue;
                assertTrue(pl.x() >= 0 && pl.x() + ART.width(pl.id()) <= Pages.W - 1 && pl.y() >= 0 && pl.y() + ART.height(pl.id()) <= bottom, "drawn outside: " + pl);
            }
        }
    }

    @Test
    void nothingIsDrawnBehindTheCosmeticsButPlainPanels() {
        java.util.regex.Pattern plainArt = java.util.regex.Pattern.compile("v3_pn_[a-z0-9_]+|v[45]_[a-z0-9_]+|v3_carta(_s_[a-z]+)?|v3_roupeiro|v3_mais|v2_etq_.*");
        for (Sheet sheet : everyPage()) {
            for (Sheet.Placed pl : sheet.placed()) {
                if (ART.has(pl.id())) assertTrue(plainArt.matcher(pl.id()).matches(), "ornament " + pl.id());
            }
        }
    }

    // ---- Loja

    @Test
    void everyShopStateFits() {
        for (int products : new int[]{0, 1, 3, 6, 7, 12, 13}) {
            FakeCosmetics fake = withProducts(products);
            for (int page = 0; page < 3; page++) {
                for (int i = 0; i < Math.max(1, products); i++) {
                    assertSound(draw(fake, GuiState.of(Tab.LOJA).withShopIndex(i).withPage(page)), products + " products, page " + page + ", index " + i);
                }
            }
        }
        FakeCosmetics fake = withProducts(4);
        fake.balance = 0;
        assertSound(draw(fake, GuiState.of(Tab.LOJA)), "no money");
        fake.showcase = new Showcase(1, fake.showcase.start(), fake.showcase.end(), List.of());
        assertSound(draw(fake, GuiState.of(Tab.LOJA)), "empty showcase");
    }

    // ---- Coleção

    // ---- Presets

    @Test
    void thePresetsFitAndEachStateHasItsActions() {
        FakeCosmetics fake = new FakeCosmetics(14);
        Sheet sheet = draw(fake, GuiState.of(Tab.PRESETS));
        assertSound(sheet, "presets");
        String text = plain(sheet);
        assertTrue(text.contains(Texts.t("gui.acao.equipar")) && text.contains(Texts.t("gui.acao.atualizar"))
                && text.contains(Texts.t("gui.acao.salvar")) && text.contains(Texts.t("gui.acao.desbloquear")), text);
        assertEquals(4, sheet.placed().stream().filter(pl -> pl.id().equals("v3_roupeiro")).count());
        fake.balance = 0;
        Sheet broke = draw(fake, GuiState.of(Tab.PRESETS));
        assertSound(broke, "locked, no money");
        assertTrue(plain(broke).contains(Texts.t("gui.motivo.sem-saldo-curto")));
        assertTrue(broke.areas().size() < sheet.areas().size(), "no click on Desbloquear without money");
    }

    // ---- confirmations (CDR-16)

    @Test
    void everyConfirmationFitsAndHasTwoButtons() {
        FakeCosmetics fake = withProducts(4);
        for (Confirm c : List.of(Confirm.buy("chapeu_0", "Acessórios 0", 500), Confirm.unlock(3, 5000), Confirm.update(1))) {
            Sheet sheet = draw(fake, GuiState.of(Tab.PRESETS).withConfirm(c));
            assertSound(sheet, c.kind().toString());
            String text = plain(sheet);
            assertTrue(text.contains(Texts.t("gui.acao.confirmar")) && text.contains(Texts.t("gui.acao.voltar")), text);
        }
        // a confirmation replaces the page: the cards of the Loja are gone
        assertTrue(ids(draw(fake, GuiState.of(Tab.PRESETS).withConfirm(Confirm.update(1)))).stream().noneMatch(id -> id.startsWith("v3_pn_lc")));
    }

    // ---- Ver mais (CDR-20)

    /** An Actions that remembers what the clicks asked for. */
    private static final class Recorder implements Actions {
        final List<String> calls = new ArrayList<>();

        public void open(org.bukkit.entity.Player player, GuiState state) { calls.add("open"); }
        public void equip(org.bukkit.entity.Player player, GuiState state, String id) { calls.add("equip " + id); }
        public void unequip(org.bukkit.entity.Player player, GuiState state, String id) { calls.add("unequip " + id); }
        public void confirm(org.bukkit.entity.Player player, GuiState state) { calls.add("confirm"); }
        public void preview(org.bukkit.entity.Player player, GuiState state, String id) { calls.add("preview " + id); }
        public void savePreset(org.bukkit.entity.Player player, GuiState state, int slot) { calls.add("save " + slot); }
        public void applyPreset(org.bukkit.entity.Player player, GuiState state, int slot) { calls.add("apply " + slot); }
    }

    private static Pages.Action actionOf(FakeCosmetics fake, GuiState state, String id, Actions actions) {
        Snapshot snap = Snapshot.collect(fake, null, state, NOW);
        Painter p = new Painter(Pages.sheet(ART), SAMPLES, Tips.PLAIN, actions, snap, state, UUID.randomUUID());
        return Pages.action(p, new Snapshot.Card(fake.entry(id).orElseThrow(), fake.state(null, id)));
    }

    @Test
    void theMainActionFollowsTheStateAndRemoverNeverEquips() {
        FakeCosmetics fake = new FakeCosmetics(14);
        fake.balance = 100;
        GuiState st = GuiState.of(Tab.LOJA);
        Recorder rec = new Recorder();
        // EQUIPPED: Remover is unequip, never the toggle that equips again
        Pages.Action worn = actionOf(fake, st, "chapeu_2", rec);
        assertEquals(Texts.t("gui.acao.remover"), worn.label());
        worn.run().accept(null);
        assertEquals(List.of("unequip chapeu_2"), rec.calls);
        // OWNED: Equipar
        Pages.Action owned = actionOf(fake, st, "chapeu_1", rec);
        assertEquals(Texts.t("gui.acao.equipar"), owned.label());
        // LOCKED, sold, no money: Comprar Cash opens the official store (https), without inventing an address
        Pages.Action cash = actionOf(fake, st, "chapeu_0", rec);
        assertEquals(Texts.t("gui.acao.comprar-cash"), cash.label());
        assertTrue(cash.url() != null && cash.url().startsWith("https://"), cash.url());
        // LOCKED, sold, with money: Comprar, which asks first
        fake.balance = 1_000_000;
        Pages.Action buy = actionOf(fake, st, "chapeu_0", rec);
        assertEquals(Texts.t("gui.acao.comprar"), buy.label());
        assertTrue(buy.next().confirm() != null);
        // event only: Requisito especial with the condition
        fake.states.put("chapeu_2", OwnState.LOCKED);
        Pages.Action event = actionOf(fake, st, "chapeu_2", rec);
        assertEquals(Texts.t("gui.motivo.requisito"), event.label());
        assertTrue(event.hint().contains(com.hibiscusmc.hmccosmetics.fearland.model.Origin.EVENTO.title()), event.hint());
    }

    // ---- Equipados (CDR-21)

    // ---- Presets (CDR-22)

    @Test
    void aSavedPresetShowsEveryMiniatureOrPlusNAndNeverTwoArbitraryOnes() {
        assertEquals(1, PresetsPage.miniatures(1));
        assertEquals(4, PresetsPage.miniatures(4));
        assertEquals(3, PresetsPage.miniatures(5));
        assertEquals(3, PresetsPage.miniatures(30));
        for (int n : new int[]{1, 2, 3, 4, 5, 9}) {
            FakeCosmetics fake = new FakeCosmetics(14);
            List<String> ids = new ArrayList<>();
            for (Category c : Category.values()) if (ids.size() < n) ids.add(fake.catalog.get(c).get(0).id());
            fake.presets.set(0, new com.hibiscusmc.hmccosmetics.fearland.model.PresetView(1, "Preset 1", true, true, 0, ids));
            Sheet sheet = draw(fake, GuiState.of(Tab.PRESETS));
            assertSound(sheet, n + " cosmetics");
            long thumbs = sheet.placed().stream().filter(pl -> pl.id().startsWith("thumb_")).count();
            assertEquals(PresetsPage.miniatures(n), thumbs, n + " cosmetics");
            assertEquals(n > 4, ids(sheet).contains("v3_mais"), n + " cosmetics");
            if (n > 4) assertTrue(plain(sheet).contains("+" + (n - 3)));
        }
    }

    // ---- Top (CDR-22)

    // ---- art

    @Test
    void everyPieceTheCodeAsksForIsInTheCharmap() {
        List<String> missing = new ArrayList<>();
        for (var r : br.fearland.core.rarity.Rarity.values()) {
            for (String id : List.of("v2_etq_" + r.id(), "v3_carta_s_" + r.id(), "v3_pn_lc0s_" + r.id(), "v3_pn_lc1s_" + r.id())) {
                if (!ART.has(id)) missing.add(id);
            }
        }
        for (String id : List.of("v3_carta", "v3_roupeiro", "v3_mais", "r_alvo_1", "r_alvo_128")) {
            if (!ART.has(id)) missing.add(id);
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void theNumbersAreFormattedWithDots() {
        assertEquals("12.345", Format.number(12_345));
        assertEquals("1.000.000", Format.number(1_000_000));
        assertEquals("5h 07m", Format.hoursMinutes(java.time.Duration.ofMinutes(307)));
    }
}
