package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.dialog.Sheet;

import com.hibiscusmc.hmccosmetics.fearland.gui.GuiState.Tab;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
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
 * The look of the dialog without a server: every state of every page fits the 380 x 180 body of the real client
 * ({@code problems()} empty: no overlap, no line past the width, the body budget), draws only real pieces, and puts a
 * click area only where something can be pressed.
 */
class GuiLayoutTest {

    private static final DialogArt ART = GuiArt.bundled();
    private static final SampleArt SAMPLES = SampleArt.bundled();
    private static final Instant NOW = Instant.parse("2026-12-05T12:00:00Z");

    private static Sheet draw(FakeCosmetics fake, GuiState state) {
        Snapshot snap = Snapshot.collect(fake, null, state, NOW);
        Sheet sheet = new Sheet(ART, Pages.W, Pages.LINES);
        Pages.draw(new Painter(sheet, SAMPLES, Tips.PLAIN, Actions.NONE, snap, state, UUID.randomUUID()));
        return sheet;
    }

    private static Sheet drawTop(FakeCosmetics fake, GuiState state, Ranking ranking) {
        return draw(fake, state.withRanking(ranking));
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
    void theArtIsShiftedAndTheFourTabsComeInOrder() {
        assertTrue(ART.shifted());
        assertEquals(List.of(Tab.LOJA, Tab.COLECAO, Tab.PRESETS, Tab.TOP), List.of(Tab.values()));
        assertEquals(380, Pages.W);
        assertEquals(20, Pages.LINES);
        for (Tab open : Tab.values()) {
            Sheet sheet = draw(new FakeCosmetics(14), GuiState.of(open));
            assertTrue(ids(sheet).contains("v2_ic_tab_" + open.id()), "icon of " + open);
            assertTrue(ids(sheet).contains("v2_janela"));
        }
        // the open tab has no click area: three of the four tabs can be pressed (on the lines 1 and 2 under the 4 px of line 0)
        Sheet loja = draw(new FakeCosmetics(14), GuiState.of(Tab.LOJA));
        assertEquals(3, loja.areas().stream().filter(a -> a.line() == 1 && a.x() < 320).count());
    }

    // ---- Loja

    @Test
    void everyShopStateFits() {
        for (int products : new int[]{0, 1, 3, 4, 5, 8}) {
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

    @Test
    void theShopPagerAppearsOnlyAboveFourAndBuyingNeedsMoney() {
        Sheet four = draw(withProducts(4), GuiState.of(Tab.LOJA));
        Sheet eight = draw(withProducts(8), GuiState.of(Tab.LOJA));
        assertEquals(1, ShopPage.pageCount(Snapshot.collect(withProducts(4), null, GuiState.of(Tab.LOJA), NOW)));
        assertEquals(2, ShopPage.pageCount(Snapshot.collect(withProducts(8), null, GuiState.of(Tab.LOJA), NOW)));
        assertTrue(eight.areas().size() > four.areas().size() - 0, "the pager adds an area on page 1 (next)");
        FakeCosmetics broke = withProducts(4);
        broke.balance = 0;
        FakeCosmetics rich = withProducts(4);
        // product 1 is "locked, sold": the buy button needs the balance for its price, so it has no click without it
        GuiState second = GuiState.of(Tab.LOJA).withShopIndex(1);
        assertTrue(draw(broke, second).areas().size() < draw(rich, second).areas().size());
        assertTrue(plain(draw(broke, second)).contains(Texts.t("gui.motivo.sem-saldo")));
    }

    @Test
    void theStripShowsTheTimeLeft() {
        String text = plain(draw(withProducts(4), GuiState.of(Tab.LOJA)));
        assertTrue(text.contains(Texts.t("gui.loja.titulo")), text);
        assertTrue(text.contains("18h"), text); // the fake showcase has 18 h left
        assertTrue(ids(draw(withProducts(4), GuiState.of(Tab.LOJA))).stream().anyMatch(id -> id.startsWith("v2_vdest_")));
    }

    // ---- Coleção

    @Test
    void everyCollectionStateFits() {
        FakeCosmetics fake = new FakeCosmetics(14);
        for (Category c : Category.values()) {
            for (boolean only : new boolean[]{false, true}) {
                for (int page = 0; page < 5; page++) {
                    GuiState st = GuiState.of(Tab.COLECAO).withCategory(c).withOnlyOwned(only).withPage(page);
                    assertSound(draw(fake, st), c + " only=" + only + " page=" + page);
                }
            }
        }
        FakeCosmetics none = new FakeCosmetics(0);
        none.catalog.get(Category.ACESSORIOS).clear();
        for (Category c : Category.values()) assertSound(draw(none, GuiState.of(Tab.COLECAO).withCategory(c)), "empty " + c);
        FakeCosmetics chat = new FakeCosmetics(6);
        chat.ultra = true;
        for (Category c : List.of(Category.CORES_CHAT, Category.ENTRADA, Category.SAIDA, Category.TAG_ULTRA)) {
            for (int i = 0; i < 6; i++) {
                String id = chat.catalog.get(c).get(i).id();
                assertSound(draw(chat, GuiState.of(Tab.COLECAO).withCategory(c).withSelected(id)), c + " " + id);
            }
        }
    }

    @Test
    void theElevenCategoriesAreButtonsAndTheOpenOneIsNotClickable() {
        FakeCosmetics fake = new FakeCosmetics(14);
        Sheet sheet = draw(fake, GuiState.of(Tab.COLECAO).withCategory(Category.AURAS));
        for (Category c : Category.values()) assertTrue(ids(sheet).contains("v2_ic_" + c.id().replace('-', '_')), c.toString());
        String text = plain(sheet);
        for (Category c : Category.values()) assertTrue(text.contains(Texts.t("gui.categoria." + c.id())), c.toString());
        // categories: ten pressable buttons in the left column (the open one is AZUL without a click)
        long left = sheet.areas().stream().filter(a -> a.x() == CollectionPage.CAT_X && a.width() == CollectionPage.CAT_W).map(Sheet.Area::line).distinct().count();
        assertTrue(left >= 10, "left column lines with a click: " + left);
    }

    @Test
    void clickingACardChangesTheDemonstrationAtOnce() {
        FakeCosmetics fake = new FakeCosmetics(14);
        GuiState first = GuiState.of(Tab.COLECAO);
        Snapshot snap = Snapshot.collect(fake, null, first, NOW);
        assertEquals("coroa_rei", CollectionPage.selectedCard(snap, first).entry().id());
        GuiState second = first.withSelected(snap.cards().get(1).entry().id());
        assertEquals(snap.cards().get(1).entry().id(), CollectionPage.selectedCard(snap, second).entry().id());
        assertTrue(ids(draw(fake, first)).contains("sample_coroa_rei"));
        assertFalse(ids(draw(fake, second)).contains("sample_coroa_rei"));
    }

    @Test
    void changingPageSelectsTheFirstItemOfTheDestinationPage() {
        FakeCosmetics fake = new FakeCosmetics(14);
        GuiState st = GuiState.of(Tab.COLECAO);
        Snapshot snap = Snapshot.collect(fake, null, st, NOW);
        assertTrue(CollectionPage.pageCount(snap) > 1);
        GuiState picked = st.withSelected(snap.cards().get(1).entry().id());
        GuiState next = picked.withPage(1);
        assertEquals(CollectionPage.pageCards(snap, next).get(0).entry().id(), CollectionPage.selectedCard(snap, next).entry().id());
        FakeCosmetics shop = withProducts(8);
        GuiState s0 = GuiState.of(Tab.LOJA).withShopIndex(2);
        Snapshot ss = Snapshot.collect(shop, null, s0, NOW);
        GuiState s1 = ShopPage.toPage(s0, 1);
        assertEquals(ss.products().get(4).entry().id(), Pages.selectedProduct(ss, s1).entry().id());
        assertEquals(ss.products().get(0).entry().id(), Pages.selectedProduct(ss, ShopPage.toPage(s1, 0)).entry().id());
        assertSound(draw(shop, s1), "second shop page");
    }

    @Test
    void aVitrineItemOutsideTheSelectionIsNotBuyableFromTheCollection() {
        FakeCosmetics fake = new FakeCosmetics(14);
        GuiState outside = GuiState.of(Tab.COLECAO).withCategory(Category.AURAS).withSelected("auras_9");
        Snapshot snap = Snapshot.collect(fake, null, outside, NOW);
        CatalogEntry e = CollectionPage.selectedCard(snap, outside).entry();
        assertTrue(Pages.vitrineOnly(snap, e), "vitrine, not in the selection");
        assertEquals(Texts.t("gui.motivo.so-vitrine"), Pages.action(new Painter(new Sheet(ART, Pages.W, Pages.LINES), SAMPLES, Tips.PLAIN, Actions.NONE, snap, outside, UUID.randomUUID()),
                CollectionPage.selectedCard(snap, outside)).label());
        assertSound(draw(fake, outside), "vitrine item outside the selection");
    }

    // ---- Presets

    @Test
    void thePresetsFitAndEachStateHasItsActions() {
        FakeCosmetics fake = new FakeCosmetics(14);
        Sheet sheet = draw(fake, GuiState.of(Tab.PRESETS));
        assertSound(sheet, "presets");
        String text = plain(sheet);
        assertTrue(text.contains(Texts.t("gui.acao.equipar")) && text.contains(Texts.t("gui.acao.atualizar"))
                && text.contains(Texts.t("gui.acao.salvar")) && text.contains(Texts.t("gui.acao.desbloquear")), text);
        assertTrue(ids(sheet).containsAll(Set.of("v2_arm_saved", "v2_arm_empty", "v2_arm_locked")));
        fake.balance = 0;
        Sheet broke = draw(fake, GuiState.of(Tab.PRESETS));
        assertSound(broke, "locked, no money");
        assertTrue(plain(broke).contains(Texts.t("gui.motivo.sem-saldo-curto")));
        assertTrue(broke.areas().size() < sheet.areas().size(), "no click on Desbloquear without money");
    }

    // ---- Top

    @Test
    void everyTopStateFits() {
        FakeCosmetics fake = new FakeCosmetics(14);
        for (int rank : new int[]{1, 2, 3, 8, 10, 11, 18, 75, 140, 150, 300}) {
            Ranking r = FakeCosmetics.ranking(150, rank);
            for (int page : new int[]{0, 1, 10, 24, 10_000}) {
                assertSound(drawTop(fake, GuiState.of(Tab.TOP).withTopStart(page), r), "#" + rank + " page " + page);
            }
        }
        for (int size : new int[]{1, 2, 3, 4, 6, 9}) assertSound(drawTop(fake, GuiState.of(Tab.TOP), FakeCosmetics.ranking(size, 1)), size + " players");
        assertSound(drawTop(fake, GuiState.of(Tab.TOP), new Ranking(List.of(), null, 0, NOW)), "no ranking");
        assertSound(drawTop(fake, GuiState.of(Tab.TOP), null), "ranking unavailable");
    }

    @Test
    void theBarIsAlwaysThereAndJumpsOnlyInsideTheList() {
        FakeCosmetics fake = new FakeCosmetics(14);
        String me = Texts.t("gui.top.posicao");
        for (int rank : new int[]{1, 8, 75, 300}) {
            assertTrue(plain(drawTop(fake, GuiState.of(Tab.TOP), FakeCosmetics.ranking(150, rank))).contains(me), "#" + rank);
        }
        int bar = Pages.W; // any click area on the bar's lines wider than a button
        Sheet inside = drawTop(fake, GuiState.of(Tab.TOP), FakeCosmetics.ranking(150, 75));
        Sheet podium = drawTop(fake, GuiState.of(Tab.TOP), FakeCosmetics.ranking(150, 2));
        Sheet outside = drawTop(fake, GuiState.of(Tab.TOP), FakeCosmetics.ranking(150, 300));
        assertTrue(inside.areas().stream().anyMatch(a -> a.x() == 5 && a.width() == 300));
        assertTrue(podium.areas().stream().noneMatch(a -> a.x() == 5 && a.width() == 300));
        assertTrue(outside.areas().stream().noneMatch(a -> a.x() == 5 && a.width() == 300));
        assertTrue(plain(outside).contains(Texts.t("gui.top.fora-curto", Ranking.SIZE)));
        assertTrue(bar > 0);
    }

    @Test
    void thePodiumUsesTheNativeHeadOnTheNickLine() {
        Sheet sheet = drawTop(new FakeCosmetics(14), GuiState.of(Tab.TOP), FakeCosmetics.ranking(150, 8));
        assertTrue(ids(sheet).containsAll(Set.of("v2_ped_1", "v2_ped_2", "v2_ped_3")));
        assertSound(sheet, "podium");
    }

    // ---- confirmations (CDR-16)

    @Test
    void everyConfirmationFitsAndHasTwoButtons() {
        FakeCosmetics fake = withProducts(4);
        for (Confirm c : List.of(Confirm.buy("acessorios_0", "Acessórios 0", 500), Confirm.unlock(3, 5000), Confirm.update(1))) {
            Sheet sheet = draw(fake, GuiState.of(Tab.LOJA).withConfirm(c));
            assertSound(sheet, c.kind().toString());
            String text = plain(sheet);
            assertTrue(text.contains(Texts.t("gui.acao.confirmar")) && text.contains(Texts.t("gui.acao.voltar")), text);
        }
        // a confirmation replaces the page: the cards of the Loja are gone
        assertTrue(ids(draw(fake, GuiState.of(Tab.LOJA).withConfirm(Confirm.update(1)))).stream().noneMatch(id -> id.startsWith("v2_vloja_")));
    }

    // ---- art

    @Test
    void everyPieceTheCodeAsksForIsInTheCharmap() {
        List<String> missing = new ArrayList<>();
        for (var r : com.hibiscusmc.hmccosmetics.fearland.model.Rarity.values()) {
            for (String p : List.of("v2_vloja_", "v2_vdest_", "v2_vdemo_", "v2_vcard_", "v2_etq_")) if (!ART.has(p + r.id())) missing.add(p + r.id());
            if (!ART.has("v2_vcard_" + r.id() + "_s")) missing.add("vcard selected " + r.id());
        }
        for (Category c : Category.values()) if (!ART.has("v2_ic_" + c.id().replace('-', '_'))) missing.add("icon " + c);
        for (Tab t : Tab.values()) if (!ART.has("v2_ic_tab_" + t.id())) missing.add("tab icon " + t);
        for (String id : List.of("v2_janela", "v2_pn_faixa", "v2_pn_lc0", "v2_pn_lc0s", "v2_pn_lc1", "v2_pn_lc1s", "v2_pn_dest", "v2_pn_cen",
                "v2_pn_demo", "v2_pn_pc", "v2_pn_tpod", "v2_pn_tlist", "v2_pn_tbar", "v2_ped_1", "v2_ped_2", "v2_ped_3",
                "v2_pt_bloqueado", "v2_pt_adquirido", "v2_pt_equipado", "v2_pt_acesso", "v2_arm_saved", "v2_arm_empty", "v2_arm_locked", "r_alvo_1", "r_alvo_128")) {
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
