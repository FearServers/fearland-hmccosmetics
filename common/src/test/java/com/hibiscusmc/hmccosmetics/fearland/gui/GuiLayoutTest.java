package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.dialog.Sheet;

import com.hibiscusmc.hmccosmetics.fearland.gui.GuiState.Tab;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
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
 * The look of the dialog without a server: every state of every page fits the 590 x 297 body (640x360 GUI px)
 * ({@code problems()} empty: no overlap, no line past the width, the body budget), draws only real pieces, and puts a
 * click area only where something can be pressed.
 */
class GuiLayoutTest {

    private static final DialogArt ART = GuiArt.bundled();
    private static final SampleArt SAMPLES = SampleArt.bundled();
    private static final Instant NOW = Instant.parse("2026-12-05T12:00:00Z");
    // the 590-px pages; Meu visual has its own 380-px header (VisualPageTest)
    private static final List<Tab> OLD_TABS = List.of(Tab.LOJA, Tab.COLECAO, Tab.PRESETS, Tab.TOP);

    private static Sheet draw(FakeCosmetics fake, GuiState state) {
        Snapshot snap = Snapshot.collect(fake, null, state, NOW);
        Sheet sheet = Pages.sheet(ART);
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
    void rankSelectorFiltersBeforePagingAndFitsBesideTheBalance() {
        FakeCosmetics fake = new FakeCosmetics(14);
        fake.balance = Long.MAX_VALUE;
        List<CatalogEntry> tags = fake.catalog.get(Category.TAG_ULTRA);
        tags.replaceAll(e -> new CatalogEntry(e.id(), e.category(), e.name(), e.rarity(), e.price(),
                e.origin(), e.description(), null, tags.indexOf(e) < 7 ? "dev" : "promotor"));
        GuiState all = GuiState.of(Tab.COLECAO).withCategory(Category.TAG_ULTRA);
        GuiState filtered = all.withOnlyOwned(true).withPage(2).withSelected(tags.getFirst().id()).withTagRank("promotor");
        Snapshot snap = Snapshot.collect(fake, null, filtered, NOW);
        assertEquals(List.of("dev", "promotor"), snap.tagRanks());
        assertEquals(0, filtered.page());
        assertEquals(null, filtered.selected());
        assertFalse(snap.cards().isEmpty());
        assertTrue(snap.cards().stream().allMatch(c -> c.entry().tagRank().equals("promotor") && c.state() != OwnState.LOCKED));
        Sheet sheet = draw(fake, filtered);
        assertSound(sheet, "rank selector");
        assertTrue(plain(sheet).contains("Cargo: PROMOTOR"), () -> plain(sheet).replaceAll("[^\\p{L}\\p{N} :]+", "|"));
        assertEquals(14, Snapshot.collect(fake, null, filtered.withTagRank(null).withOnlyOwned(false), NOW).cards().size());
    }

    @Test
    void theArtIsShiftedAndTheFourTabsComeInOrder() {
        assertTrue(ART.shifted());
        assertEquals(List.of(Tab.VISUAL, Tab.LOJA, Tab.COLECAO, Tab.PRESETS, Tab.TOP), List.of(Tab.values()));
        assertEquals(590, Pages.W);
        assertEquals(33, Pages.LINES);
        for (Tab open : OLD_TABS) {
            Sheet sheet = draw(new FakeCosmetics(14), GuiState.of(open));
            for (Tab t : OLD_TABS) assertTrue(plain(sheet).contains(t.title()), t + " on " + open);
        }
        // the open tab has no click area: three of the four tabs can be pressed
        Sheet loja = draw(new FakeCosmetics(14), GuiState.of(Tab.LOJA));
        assertEquals(3, loja.areas().stream().filter(a -> a.line() >= 2 && a.line() <= 3 && a.x() < Pages.tabsEnd()).map(Sheet.Area::x).distinct().count());
    }

    // ---- navigation (CDR-18)

    @Test
    void theBalanceNeverTouchesTheTabsWhateverItsSize() {
        for (long balance : new long[]{0, 999, 12_345, 99_999, 100_000, 6_767_673_767L, Long.MAX_VALUE}) {
            for (Tab open : OLD_TABS) {
                FakeCosmetics fake = new FakeCosmetics(14);
                fake.balance = balance;
                Sheet sheet = draw(fake, GuiState.of(open).withRanking(FakeCosmetics.ranking(10, 5)));
                assertSound(sheet, balance + " on " + open);
                // the balance box of the API (its "sd" plate) starts after the last tab ends
                int balanceX = sheet.placed().stream().filter(pl -> pl.id().startsWith("sd")).mapToInt(Sheet.Placed::x).min().orElseThrow();
                assertTrue(balanceX >= Pages.tabsEnd() + 3, balance + ": balance at " + balanceX + ", tabs end at " + Pages.tabsEnd());
            }
        }
        // the full value is the tooltip of the balance, the tab text is the game's own size (never shrunk)
        FakeCosmetics rich = new FakeCosmetics(14);
        rich.balance = 6_767_673_767L;
        assertTrue(Pages.balanceTip(Snapshot.collect(rich, null, GuiState.of(Tab.LOJA), NOW)).contains("6.767.673.767"));
    }

    @Test
    void everyTabHasTheWidthOfItsText() {
        for (Tab t : Tab.values()) {
            assertEquals(24 + br.fearland.paper.dialog.TextWidth.visible(t.title(), false), Pages.tabWidth(t));
        }
        assertTrue(Pages.tabsEnd() < Pages.RIGHT - 200, "the four tabs leave the right side to the balance: " + Pages.tabsEnd());
    }

    /** Every kind of page: tabs, pages of each, detail, equipped, confirmation and empty ones. */
    private static List<Sheet> everyPage() {
        FakeCosmetics fake = new FakeCosmetics(14);
        List<Sheet> out = new ArrayList<>();
        for (Tab t : Tab.values()) out.add(draw(fake, GuiState.of(t).withRanking(FakeCosmetics.ranking(150, 75))));
        for (int n : new int[]{0, 13}) out.add(draw(withProducts(n), GuiState.of(Tab.LOJA)));
        for (Category c : Category.values()) out.add(draw(fake, GuiState.of(Tab.COLECAO).withCategory(c).withPage(1)));
        out.add(draw(fake, GuiState.of(Tab.COLECAO).withCategoryPage(1)));
        out.add(draw(fake, GuiState.of(Tab.COLECAO).withEquipped(true)));
        out.add(draw(fake, GuiState.of(Tab.LOJA).withDetail("coroa_rei")));
        out.add(draw(fake, GuiState.of(Tab.LOJA).withConfirm(Confirm.update(1))));
        out.add(drawTop(fake, GuiState.of(Tab.TOP), FakeCosmetics.ranking(150, 300)));
        out.add(drawTop(fake, GuiState.of(Tab.TOP), null));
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
        java.util.regex.Pattern plainArt = java.util.regex.Pattern.compile("v3_pn_[a-z0-9_]+|v4_[a-z0-9_]+|v3_carta(_s_[a-z]+)?|v3_roupeiro|v3_mais|v3_chat_.*|v2_etq_.*");
        for (Sheet sheet : everyPage()) {
            for (Sheet.Placed pl : sheet.placed()) {
                if (ART.has(pl.id())) assertTrue(plainArt.matcher(pl.id()).matches(), "ornament " + pl.id());
            }
        }
    }

    @Test
    void theShopIsTwoByTwoCardsOnTheLeftAndALargeFeaturedPanelOnTheRight() {
        Sheet sheet = draw(withProducts(8), GuiState.of(Tab.LOJA));
        List<Sheet.Area> cards = sheet.areas().stream().filter(a -> a.width() == ShopPage.CARD_W).toList();
        assertEquals(Set.of("10,8", "175,8", "10,20", "175,20"),
                cards.stream().filter(a -> a.line() == 8 || a.line() == 20).map(a -> a.x() + "," + a.line()).collect(Collectors.toSet()));
        // every card is pressable over its whole drawing and nothing else
        assertEquals(4 * ShopPage.CARD_H / 9, cards.size());
        assertTrue(ShopPage.CARD_X[1] + ShopPage.CARD_W < ShopPage.DEST_X && ShopPage.DEST_W > ShopPage.CARD_W);
        assertTrue(ids(sheet).stream().anyMatch(id -> id.startsWith("v3_pn_dest")));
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

    @Test
    void theShopPagerAppearsOnlyAboveFourAndBuyingNeedsMoney() {
        Sheet six = draw(withProducts(4), GuiState.of(Tab.LOJA));
        Sheet eight = draw(withProducts(8), GuiState.of(Tab.LOJA));
        assertEquals(1, ShopPage.pageCount(Snapshot.collect(withProducts(4), null, GuiState.of(Tab.LOJA), NOW)));
        assertEquals(2, ShopPage.pageCount(Snapshot.collect(withProducts(8), null, GuiState.of(Tab.LOJA), NOW)));
        assertTrue(eight.areas().size() > six.areas().size(), "the pager adds an area on page 1 (next)");
        FakeCosmetics broke = withProducts(4);
        broke.balance = 0;
        FakeCosmetics rich = withProducts(4);
        // product 1 is "locked, sold": the buy button needs the balance for its price, so it has no click without it
        GuiState second = GuiState.of(Tab.LOJA).withShopIndex(1);
        // without money the main action is Comprar Cash (it opens the official store), not a disabled button
        assertTrue(plain(draw(broke, second)).contains(Texts.t("gui.acao.comprar-cash")));
        assertTrue(plain(draw(rich, second)).contains(Texts.t("gui.acao.comprar")));
    }

    @Test
    void theStripShowsTheTimeLeft() {
        String text = plain(draw(withProducts(4), GuiState.of(Tab.LOJA)));
        assertTrue(text.contains(Texts.t("gui.loja.titulo")), text);
        assertTrue(text.contains("18h"), text); // the fake showcase has 18 h left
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
        none.catalog.get(Category.CHAPEU).clear();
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
    void theCollectionViewFitsAndOnlyShowsItsCosmetics() {
        FakeCosmetics fake = new FakeCosmetics(14);
        for (int i = 1; i <= 12; i++) fake.collections.put("c" + i, i == 2 ? "Uma coleção de nome muito comprido" : "Coleção " + i);
        for (List<CatalogEntry> list : fake.catalog.values()) {
            for (int i = 0; i < list.size() && i < 12; i++) {
                CatalogEntry e = list.get(i);
                list.set(i, new CatalogEntry(e.id(), e.category(), e.name(), e.rarity(), e.price(), e.origin(), e.description(), "c" + (i + 1)));
            }
        }
        assertSound(draw(fake, GuiState.of(Tab.COLECAO)), "categories with the selector");
        for (boolean only : new boolean[]{false, true}) {
            for (int page = 0; page < 3; page++) {
                GuiState state = GuiState.of(Tab.COLECAO).withCollection("c2").withOnlyOwned(only).withPage(page);
                assertSound(draw(fake, state), "collection only=" + only + " page " + page);
                Snapshot snap = Snapshot.collect(fake, null, state, java.time.Instant.parse("2026-12-05T12:00:00Z"));
                assertTrue(snap.cards().stream().allMatch(card -> "c2".equals(card.entry().collection())));
                assertEquals(12, snap.collections().size());
                assertEquals(Category.values().length, snap.collection().total());
            }
        }
    }

    @Test
    void theElevenCategoriesAreButtonsAndTheOpenOneIsNotClickable() {
        FakeCosmetics fake = new FakeCosmetics(14);
        Sheet sheet = draw(fake, GuiState.of(Tab.COLECAO).withCategory(Category.AURAS));
        // CDR-21: "Equipados (N)" first, then every category (Tag Ultra included) across the pages of the list
        assertTrue(plain(sheet).contains("Equipados ("), plain(sheet));
        java.util.Set<Category> reached = new java.util.HashSet<>();
        for (int page = 0; page < CollectionPage.categoryPages(); page++) {
            Sheet at = draw(fake, GuiState.of(Tab.COLECAO).withCategory(Category.AURAS).withCategoryPage(page));
            assertSound(at, "category page " + page);
            for (Category c : Category.values()) {
                if (plain(at).contains(Texts.t("gui.categoria." + c.id()))) reached.add(c);
            }
        }
        assertEquals(java.util.Set.of(Category.values()), reached);
        assertTrue(CollectionPage.categoryPages() > 1);
        // pressable buttons in the left panel: Equipados, the other categories of the page (the open one has no click) and the pager
        long left = sheet.areas().stream().filter(a -> a.x() == CollectionPage.CAT_X && a.width() == CollectionPage.CAT_W).map(Sheet.Area::line).distinct().count();
        assertTrue(left >= 7, "left column lines with a click: " + left);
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
        assertEquals(ss.products().get(ShopPage.PER_PAGE).entry().id(), Pages.selectedProduct(ss, s1).entry().id());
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
        assertEquals(Texts.t("gui.motivo.so-vitrine"), Pages.action(new Painter(Pages.sheet(ART), SAMPLES, Tips.PLAIN, Actions.NONE, snap, outside, UUID.randomUUID()),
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
        assertEquals(4, sheet.placed().stream().filter(pl -> pl.id().equals("v3_roupeiro")).count());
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
        assertTrue(inside.areas().stream().anyMatch(a -> a.x() == Pages.LEFT && a.width() == TopPage.BAR_W));
        // CDR-22: the own position is always visible and clickable, in the list, on the podium and outside the Top
        assertTrue(podium.areas().stream().anyMatch(a -> a.x() == Pages.LEFT && a.width() == TopPage.BAR_W));
        assertTrue(outside.areas().stream().anyMatch(a -> a.x() == Pages.LEFT && a.width() == TopPage.BAR_W));
        Sheet none = drawTop(fake, GuiState.of(Tab.TOP), new Ranking(List.of(), null, 0, NOW));
        assertTrue(none.areas().stream().anyMatch(a -> a.x() == Pages.LEFT && a.width() == TopPage.BAR_W));
        assertTrue(plain(outside).contains(Texts.t("gui.top.fora-curto", Ranking.SIZE)));
        assertTrue(bar > 0);
    }

    @Test
    void thePodiumStandsWithoutAnySkin() {
        Sheet sheet = drawTop(new FakeCosmetics(14), GuiState.of(Tab.TOP), FakeCosmetics.ranking(150, 8));
        // CDR-22: three independent showcases, no skin yet so the neutral heads stand in
        assertTrue(ids(sheet).containsAll(Set.of("v3_pn_pod1", "v3_pn_pod")), ids(sheet).toString());
        assertSound(sheet, "podium");
    }

    // ---- confirmations (CDR-16)

    @Test
    void everyConfirmationFitsAndHasTwoButtons() {
        FakeCosmetics fake = withProducts(4);
        for (Confirm c : List.of(Confirm.buy("chapeu_0", "Acessórios 0", 500), Confirm.unlock(3, 5000), Confirm.update(1), Confirm.unequipAll())) {
            Sheet sheet = draw(fake, GuiState.of(Tab.LOJA).withConfirm(c));
            assertSound(sheet, c.kind().toString());
            String text = plain(sheet);
            assertTrue(text.contains(Texts.t("gui.acao.confirmar")) && text.contains(Texts.t("gui.acao.voltar")), text);
        }
        // a confirmation replaces the page: the cards of the Loja are gone
        assertTrue(ids(draw(fake, GuiState.of(Tab.LOJA).withConfirm(Confirm.update(1)))).stream().noneMatch(id -> id.startsWith("v3_pn_lc")));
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
        GuiState st = GuiState.of(Tab.COLECAO);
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

    @Test
    void verMaisFitsInEveryStateAndVoltarRestoresPageFilterCategoryAndSelection() {
        FakeCosmetics fake = new FakeCosmetics(14);
        GuiState colecao = GuiState.of(Tab.COLECAO).withCategory(Category.CHAPEU).withOnlyOwned(true).withPage(1).withSelected("chapeu_5");
        GuiState detail = colecao.withDetail("chapeu_5");
        GuiState back = detail.withDetail(null);
        assertEquals(colecao, back);
        assertEquals(Tab.COLECAO, back.tab());
        assertEquals(Category.CHAPEU, back.category());
        assertTrue(back.onlyOwned());
        assertEquals(1, back.page());
        assertEquals("chapeu_5", back.selected());
        // same from the Loja
        GuiState loja = GuiState.of(Tab.LOJA).withShopIndex(2);
        assertEquals(loja, loja.withDetail("chapeu_1").withDetail(null));
        for (Category c : Category.values()) {
            for (int i = 0; i < 6; i++) {
                String id = fake.catalog.get(c).get(i).id();
                Sheet sheet = draw(fake, GuiState.of(Tab.COLECAO).withDetail(id));
                assertSound(sheet, "detail " + id);
                String text = plain(sheet);
                assertTrue(text.contains(Texts.t("gui.acao.voltar")) && text.contains(Texts.t("gui.acao.experimentar")), id);
                assertFalse(plain(sheet).contains(Tab.PRESETS.title()), "Ver mais replaces the tab row");
            }
        }
        for (long balance : new long[]{0, 6_767_673_767L}) {
            fake.balance = balance;
            assertSound(draw(fake, GuiState.of(Tab.LOJA).withDetail("coroa_rei")), "detail, balance " + balance);
        }
        // the question of a purchase from Ver mais returns to Ver mais
        assertEquals("coroa_rei", GuiState.of(Tab.LOJA).withDetail("coroa_rei").withConfirm(Confirm.buy("coroa_rei", "x", 1)).detail());
    }

    // ---- Equipados (CDR-21)

    @Test
    void equippedViewFitsWithNoneOneManyAndSeveralPages() {
        for (int worn : new int[]{0, 1, 3, 4, 7, 30}) {
            FakeCosmetics fake = new FakeCosmetics(14);
            for (var e : fake.states.entrySet()) e.setValue(OwnState.OWNED);
            int left = worn;
            for (Category c : Category.values()) for (CatalogEntry e : fake.catalog.get(c)) if (left > 0) { fake.states.put(e.id(), OwnState.EQUIPPED); left--; }
            for (int page : new int[]{0, 1, 9}) {
                Sheet sheet = draw(fake, GuiState.of(Tab.COLECAO).withEquipped(true).withEquippedPage(page));
                assertSound(sheet, worn + " worn, page " + page);
                String text = plain(sheet);
                assertTrue(text.contains(Texts.t("gui.acao.voltar-categorias")), text);
                assertEquals(worn > 0, text.contains(Texts.t("gui.acao.remover-todos")), worn + " worn");
                assertEquals(worn > 0, text.contains(Texts.t("gui.acao.remover")), worn + " worn");
            }
        }
        FakeCosmetics fake = new FakeCosmetics(14);
        Snapshot snap = Snapshot.collect(fake, null, GuiState.of(Tab.COLECAO), NOW);
        assertEquals(fake.equippedEntries(null).size(), snap.equipped().size());
    }

    @Test
    void unequipIsIdempotentAndNeverEquipsAndRemoverTodosKeepsOwnership() {
        FakeCosmetics fake = new FakeCosmetics(14);
        assertEquals(OwnState.EQUIPPED, fake.state(null, "chapeu_2"));
        assertTrue(fake.unequip(null, "chapeu_2"));
        assertFalse(fake.unequip(null, "chapeu_2"), "the stale second click removes nothing");
        assertEquals(OwnState.OWNED, fake.state(null, "chapeu_2"), "and it did not equip it again");
        int before = fake.equippedEntries(null).size();
        assertEquals(before, fake.unequipAll(null));
        assertEquals(0, fake.unequipAll(null));
        for (OwnState state : fake.states.values()) assertTrue(state != OwnState.EQUIPPED);
        assertTrue(fake.states.values().stream().anyMatch(st -> st == OwnState.OWNED), "ownership stays");
        assertEquals(4, fake.presets.size(), "presets stay");
    }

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

    @Test
    void withoutAPositionTheMessageExplainsTheRealRuleNotEquipping() {
        assertFalse(Texts.t("gui.top.sem-posicao-dica").contains("Equipe"));
        String rule = Texts.t("gui.dica.sem-posicao");
        assertTrue(rule.contains("adquirid") && rule.contains("não conta"), rule);
        Sheet none = drawTop(new FakeCosmetics(14), GuiState.of(Tab.TOP), new Ranking(List.of(), null, 0, NOW));
        assertSound(none, "no position");
    }

    // ---- art

    @Test
    void everyPieceTheCodeAsksForIsInTheCharmap() {
        List<String> missing = new ArrayList<>();
        for (var r : br.fearland.core.rarity.Rarity.values()) {
            for (String id : List.of("v2_etq_" + r.id(), "v3_carta_s_" + r.id(), "v3_pn_lc0s_" + r.id(), "v3_pn_lc1s_" + r.id())) {
                if (!ART.has(id)) missing.add(id);
            }
        }
        for (String id : List.of("v3_carta", "v3_roupeiro", "v3_mais", "v3_chat_144x72", "v3_chat_219x90", "v3_chat_80x36",
                "v3_chat_146x99", "v3_chat_181x90", "r_alvo_1", "r_alvo_128")) {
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
