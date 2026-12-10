package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.DialogArt;

import com.hibiscusmc.hmccosmetics.fearland.gui.GuiState.Tab;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Group;
import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The look of the dialog without a server: every page fits the panel, overlaps nothing and uses only real pieces. */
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
        assertEquals(List.of(), sheet.overlaps(), what + ": overlapping pieces");
        assertEquals(List.of(), sheet.clickOverlaps(), what + ": overlapping click areas");
        for (int end : sheet.lineEnds()) assertTrue(end <= sheet.width() + 1, what + ": a line passes the panel (" + end + ")");
        assertTrue(sheet.areas().stream().noneMatch(a -> a.line() == 0), what + ": click area on line 0");
        sheet.build(); // the spaces and glyphs all exist
    }

    private static Set<String> ids(Sheet sheet) {
        return sheet.placed().stream().map(Sheet.Placed::id).collect(Collectors.toSet());
    }

    @Test
    void thereAreFourTabsFourGroupsAndElevenCategories() {
        assertEquals(4, Tab.values().length);
        assertEquals(4, Group.values().length);
        assertEquals(11, Category.values().length);
        Sheet sheet = draw(new FakeCosmetics(14), GuiState.of(Tab.COLECAO));
        for (Tab t : Tab.values()) assertTrue(ART.has("abas_" + t.id()), t.id());
        // three tabs can be clicked (not the open one), each over the two lines of the strip
        long tabAreas = sheet.areas().stream().filter(a -> a.line() == 3).count();
        assertTrue(tabAreas >= 3);
    }

    @Test
    void everyCollectionStateFitsAndOverlapsNothing() {
        FakeCosmetics fake = new FakeCosmetics(14);
        for (Category c : Category.values()) {
            for (boolean only : new boolean[]{false, true}) {
                for (int page = 0; page < 5; page++) {
                    GuiState st = GuiState.of(Tab.COLECAO).withCategory(c).withOnlyOwned(only).withPage(page);
                    Sheet sheet = draw(fake, st);
                    assertSound(sheet, c + " only=" + only + " page=" + page);
                    assertTrue(ids(sheet).contains("col_esq_" + c.name().toLowerCase()), "left panel of " + c);
                }
            }
        }
    }

    @Test
    void aVitrineItemOutsideTheSelectionIsNotBuyableFromTheCollection() {
        FakeCosmetics fake = new FakeCosmetics(14);
        GuiState outside = GuiState.of(Tab.COLECAO).withCategory(Category.AURAS).withSelected("auras_9");
        Snapshot snap = Snapshot.collect(fake, null, outside, NOW);
        assertEquals(com.hibiscusmc.hmccosmetics.fearland.model.OwnState.LOCKED, Pages.selectedCard(snap, outside).state());
        assertTrue(Pages.vitrineOnly(snap, Pages.selectedCard(snap, outside).entry()), "vitrine, not in the selection");
        // the same item once it is in the selection, a plain shop item and a free one can follow the normal flow
        fake.showcase = new com.hibiscusmc.hmccosmetics.fearland.model.Showcase(5, fake.showcase.start(), fake.showcase.end(), List.of("auras_9"));
        Snapshot inside = Snapshot.collect(fake, null, outside, NOW);
        assertFalse(Pages.vitrineOnly(inside, Pages.selectedCard(inside, outside).entry()));
        assertFalse(Pages.vitrineOnly(snap, fake.catalog.get(Category.AURAS).get(0)), "origin loja");
        assertSound(draw(fake, outside), "vitrine item in the selection");
        fake.showcase = new com.hibiscusmc.hmccosmetics.fearland.model.Showcase(6, fake.showcase.start(), fake.showcase.end(), List.of());
        assertSound(draw(fake, outside), "vitrine item outside the selection");
    }

    @Test
    void emptyAndChatCategoriesDraw() {
        FakeCosmetics none = new FakeCosmetics(0);
        none.catalog.get(Category.ACESSORIOS).clear();
        for (Category c : Category.values()) assertSound(draw(none, GuiState.of(Tab.COLECAO).withCategory(c)), "empty " + c);
        FakeCosmetics fake = new FakeCosmetics(6);
        fake.ultra = true;
        for (Category c : Category.of(Group.CHAT)) {
            for (int i = 0; i < 6; i++) {
                String id = fake.catalog.get(c).get(i).id();
                assertSound(draw(fake, GuiState.of(Tab.COLECAO).withCategory(c).withSelected(id)), c + " " + id);
            }
        }
    }

    @Test
    void clickingACardChangesTheRightPanelAtOnce() {
        FakeCosmetics fake = new FakeCosmetics(14);
        GuiState first = GuiState.of(Tab.COLECAO);
        Snapshot snap = Snapshot.collect(fake, null, first, NOW);
        assertEquals("coroa_rei", Pages.selectedCard(snap, first).entry().id());
        GuiState second = first.withSelected(snap.cards().get(1).entry().id());
        assertEquals(snap.cards().get(1).entry().id(), Pages.selectedCard(snap, second).entry().id());
        // the big sample is the clicked one's (coroa_rei has a real sample; the others fall back to the base)
        assertTrue(ids(draw(fake, first)).contains("sample_coroa_rei"));
        assertFalse(ids(draw(fake, second)).contains("sample_coroa_rei"));
        assertEquals("sample_base", SAMPLES.sampleId("does_not_exist"));
        assertEquals("card_base", SAMPLES.cardId("does_not_exist"));
        assertEquals("card_coroa_rei", SAMPLES.cardId("coroa_rei"));
    }

    @Test
    void theShopFitsAndItsBarMatchesTheProgress() {
        FakeCosmetics fake = new FakeCosmetics(14);
        for (int i = 0; i < 4; i++) assertSound(draw(fake, GuiState.of(Tab.LOJA).withShopIndex(i)), "loja " + i);
        assertEquals(0, ShopPage.litSegments(fake.showcase, fake.showcase.start()));
        assertEquals(ShopPage.SEGMENTS, ShopPage.litSegments(fake.showcase, fake.showcase.end()));
        Instant mid = fake.showcase.start().plus(java.time.Duration.between(fake.showcase.start(), fake.showcase.end()).dividedBy(2));
        assertEquals(32, ShopPage.litSegments(fake.showcase, mid));
        // 25 % of 64 = 16 segments: one piece of 16
        Instant quarter = fake.showcase.start().plus(java.time.Duration.between(fake.showcase.start(), fake.showcase.end()).dividedBy(4));
        assertEquals(16, ShopPage.litSegments(fake.showcase, quarter));
        // the showcase of the fake is 6 h in of 24 h: 25 %
        assertTrue(ids(draw(fake, GuiState.of(Tab.LOJA))).contains("seg_16"));
        fake.showcase = new com.hibiscusmc.hmccosmetics.fearland.model.Showcase(1, fake.showcase.start(), fake.showcase.end(), List.of());
        assertSound(draw(fake, GuiState.of(Tab.LOJA)), "empty showcase");
    }

    @Test
    void thePresetsFit() {
        FakeCosmetics fake = new FakeCosmetics(14);
        for (int i = 0; i < 4; i++) assertSound(draw(fake, GuiState.of(Tab.PRESETS).withPresetSlot(i)), "preset " + i);
        fake.balance = 0;
        assertSound(draw(fake, GuiState.of(Tab.PRESETS).withPresetSlot(2)), "locked, no money");
    }

    /** The unlock price has its own line: the button label used to be cut to "DESBLOQU...". */
    @Test
    void aLockedPresetShowsTheWholeUnlockLabel() {
        String text = plain(draw(new FakeCosmetics(14), GuiState.of(Tab.PRESETS).withPresetSlot(2)));
        assertTrue(text.contains("DESBLOQUEAR"), text);
        assertTrue(text.contains("Preço"), text);
    }

    private static String plain(Sheet sheet) {
        StringBuilder b = new StringBuilder();
        for (Painter.Seg s : Painter.flatten(sheet.build())) b.append(s.text());
        return b.toString();
    }

    // ---- Top

    @Test
    void theBarIsAbsentAtEightAndPresentAtEighteenSeventyFiveAndOneForty() {
        assertFalse(FakeCosmetics.ranking(150, 8).showViewerBar());
        for (int rank : new int[]{18, 75, 140, 11}) assertTrue(FakeCosmetics.ranking(150, rank).showViewerBar(), "#" + rank);
        assertFalse(FakeCosmetics.ranking(150, 10).showViewerBar());
    }

    @Test
    void theWindowCentersOnTheViewerWithNeighborsAboveAndBelow() {
        for (int rank : new int[]{18, 75, 140}) {
            Ranking r = FakeCosmetics.ranking(150, rank);
            TopView v = TopView.of(r, TopView.centerStart(r));
            assertEquals(6, v.rowCount());
            assertTrue(v.highlight() > 0 && v.highlight() < v.rows().size() - 1, "#" + rank + " has neighbors on both sides");
            assertEquals(rank, v.rows().get(v.highlight()).rank());
            // the rows are consecutive ranks
            for (int i = 1; i < v.rows().size(); i++) assertEquals(v.rows().get(i - 1).rank() + 1, v.rows().get(i).rank());
        }
        Ranking r140 = FakeCosmetics.ranking(150, 140);
        TopView v = TopView.of(r140, TopView.centerStart(r140));
        assertEquals(137, v.rows().get(0).rank());
        assertEquals(142, v.rows().get(5).rank());
    }

    @Test
    void theListReachesNumberOneFiftyAndNoFurther() {
        Ranking r = FakeCosmetics.ranking(150, 8);
        assertEquals(7, TopView.rowCount(r));
        TopView last = TopView.of(r, 10_000);
        assertEquals(150, last.rows().get(last.rows().size() - 1).rank());
        assertFalse(last.canDown());
        assertTrue(last.canUp());
        TopView first = TopView.of(r, -5);
        assertEquals(4, first.rows().get(0).rank());
        assertFalse(first.canUp());
        assertEquals(List.of(1, 2, 3), first.podium().stream().map(e -> e.rank()).toList());
        // the viewer at #8 is inside the first window and highlighted
        assertEquals(4, first.highlight());
        assertFalse(first.bar());
    }

    @Test
    void everyTopStateFitsAndTheBarFollowsTheRank() {
        FakeCosmetics fake = new FakeCosmetics(14);
        GuiState top = GuiState.of(Tab.TOP);
        for (int rank : new int[]{1, 2, 3, 8, 10, 11, 18, 75, 140, 150}) {
            Ranking r = FakeCosmetics.ranking(150, rank);
            for (int start : new int[]{0, 1, 40, TopView.centerStart(r), 10_000}) {
                Sheet sheet = drawTop(fake, top.withTopStart(start), r);
                assertSound(sheet, "#" + rank + " start " + start);
                boolean bar = rank > Ranking.NO_BAR_WITHIN;
                assertEquals(bar, ids(sheet).contains("top_barra"), "bar at #" + rank);
                assertTrue(ids(sheet).contains(bar ? "top_lista_6" : "top_lista_7"), "list size at #" + rank);
            }
        }
    }

    @Test
    void theBarIsClickableInsideTheTopAndNotOutsideIt() {
        FakeCosmetics fake = new FakeCosmetics(14);
        GuiState top = GuiState.of(Tab.TOP);
        Sheet inside = drawTop(fake, top, FakeCosmetics.ranking(150, 75));
        assertTrue(inside.areas().stream().anyMatch(a -> a.line() >= 23 && a.width() == 406));
        Ranking outside = FakeCosmetics.ranking(150, 300);
        assertTrue(outside.showViewerBar());
        Sheet out = drawTop(fake, top, outside);
        assertSound(out, "outside the top");
        assertTrue(ids(out).contains("top_barra"));
        assertTrue(out.areas().stream().noneMatch(a -> a.line() >= 23), "no click on the bar outside the top");
        // and the list never holds the viewer
        TopView v = TopView.of(outside, 0);
        assertEquals(-1, v.highlight());
    }

    @Test
    void thePodiumAndAnEmptyRankingAreHonest() {
        FakeCosmetics fake = new FakeCosmetics(14);
        Sheet few = drawTop(fake, GuiState.of(Tab.TOP), FakeCosmetics.ranking(2, 1));
        assertSound(few, "two players");
        assertTrue(ids(few).contains("pod_1") && ids(few).contains("pod_2") && ids(few).contains("pod_vazio"));
        Ranking none = new Ranking(List.of(), null, 0, NOW);
        Sheet empty = drawTop(fake, GuiState.of(Tab.TOP), none);
        assertSound(empty, "no ranking");
        assertFalse(ids(empty).contains("top_lista_7"));
        assertSound(drawTop(fake, GuiState.of(Tab.TOP), null), "ranking unavailable");
    }

    @Test
    void theWindowCentersAtTheEdges() {
        // #11 is the 8th of the list (index 7): the window starts 3 rows above it
        Ranking r = FakeCosmetics.ranking(150, 11);
        assertEquals(4, TopView.centerStart(r));
        Ranking early = FakeCosmetics.ranking(150, 12);
        assertEquals(5, TopView.centerStart(early));
        Ranking last = FakeCosmetics.ranking(150, 150);
        assertEquals(TopView.maxStart(last), TopView.centerStart(last));
        assertEquals(150, TopView.of(last, TopView.centerStart(last)).rows().get(5).rank());
        assertNotEquals(-1, TopView.of(last, TopView.centerStart(last)).highlight());
    }

    @Test
    void theNumbersAreFormattedWithDots() {
        assertEquals("12.345", Format.number(12_345));
        assertEquals("0", Format.number(0));
        assertEquals("999", Format.number(999));
        assertEquals("1.000.000", Format.number(1_000_000));
        assertEquals("5h 07m", Format.hoursMinutes(java.time.Duration.ofMinutes(307)));
    }

    @Test
    void everyPieceTheCodeAsksForIsInTheCharmap() {
        List<String> missing = new ArrayList<>();
        for (String id : List.of("r_alvo_1", "r_alvo_128", "janela", "col_cen", "col_dir", "top_barra", "top_coroa", "pod_vazio",
                "pre_n_livre", "pre_s_bloq", "loja_banner", "loja_dir", "pre_dir", "amo_pre", "bt_verde_130", "bt_off_114", "bt_verde_104", "bt_escuro_104", "bt_off_104",
                "est_bloq", "est_adq", "est_equip", "fl_cima2_on", "fl_baixo2_off", "seg_32", "seg_1", "moeda_0", "moeda_8")) {
            if (!ART.has(id)) missing.add(id);
        }
        for (int rows = 1; rows <= 7; rows++) if (!ART.has("top_lista_" + rows)) missing.add("top_lista_" + rows);
        for (int i = 0; i < 7; i++) if (!ART.has("rk_eu_" + i)) missing.add("rk_eu_" + i);
        for (var r : com.hibiscusmc.hmccosmetics.fearland.model.Rarity.values()) {
            for (String p : List.of("card_", "chat_c_", "chat_g_", "chat_m_", "amo_col_", "amo_loj_", "loja_card_")) if (!ART.has(p + r.id())) missing.add(p + r.id());
            if (!ART.has("card_" + r.id() + "_s") || !ART.has("loja_card_" + r.id() + "_s")) missing.add(r.id() + "_s");
        }
        for (Category c : Category.values()) if (!ART.has("col_esq_" + c.name().toLowerCase())) missing.add("col_esq_" + c);
        assertEquals(List.of(), missing);
    }

    // ---- v3: the faults of the owner's captures of 2.9.3-fearland.6

    /** "Capa de Poseidon" wrapped to two lines and its rarity vanished: every card shows its rarity, whatever the name. */
    @Test
    void everyCardShowsItsRarityEvenWithATwoLineName() {
        FakeCosmetics fake = new FakeCosmetics(14);
        for (Category c : Category.values()) {
            GuiState st = GuiState.of(Tab.COLECAO).withCategory(c);
            Snapshot snap = Snapshot.collect(fake, null, st, NOW);
            String text = plain(draw(fake, st));
            for (var r : com.hibiscusmc.hmccosmetics.fearland.model.Rarity.values()) {
                long cards = Pages.pageCards(snap, st).stream().filter(card -> card.entry().rarity() == r).count();
                int found = text.split(java.util.regex.Pattern.quote(r.title()), -1).length - 1;
                assertTrue(found >= cards, c + ": " + r.title() + " on " + cards + " cards, seen " + found + " times");
                long pills = draw(fake, st).placed().stream().filter(p -> p.id().startsWith("selo_" + r.id() + "_")).count();
                assertTrue(pills >= cards, c + ": " + r.title() + " pill on " + cards + " cards, seen " + pills);
            }
        }
    }

    /** v5: every shop card carries its rarity pill, also with a two-line name, and every pill is in the charmap. */
    @Test
    void everyShopCardCarriesARarityPill() {
        FakeCosmetics fake = new FakeCosmetics(14);
        Sheet shop = draw(fake, GuiState.of(Tab.LOJA));
        long pills = shop.placed().stream().filter(p -> p.id().startsWith("selo_")).count();
        assertTrue(pills >= fake.showcase.products().size(), "pills " + pills + " for " + fake.showcase.products().size() + " items");
        for (var p : shop.placed()) if (p.id().startsWith("selo_") || p.id().startsWith("gl_")) assertTrue(ART.has(p.id()), p.id());
    }

    /** The categories column had a large empty area under the groups: its foot holds the collection total. */
    @Test
    void theFootOfTheCategoriesHoldsTheCollectionTotal() {
        FakeCosmetics fake = new FakeCosmetics(14);
        for (Category c : Category.values()) {
            GuiState st = GuiState.of(Tab.COLECAO).withCategory(c);
            Snapshot snap = Snapshot.collect(fake, null, st, NOW);
            int owned = 0, total = 0;
            for (Snapshot.Count n : snap.counts().values()) { owned += n.owned(); total += n.total(); }
            String text = plain(draw(fake, st));
            assertTrue(text.contains(owned + " / " + total), c + ": " + text);
            if (c.group() != Group.CHAT) assertTrue(text.contains("A TUA COLEÇÃO"), c.toString());
        }
    }

    /** The chat panel was the card's stage made bigger: it shows the line in a chat, between two other lines. */
    @Test
    void theChatPanelShowsTheLineInAChat() {
        FakeCosmetics fake = new FakeCosmetics(6);
        String text = plain(draw(fake, GuiState.of(Tab.COLECAO).withCategory(Category.CORES_CHAT)));
        assertTrue(text.contains(Pages.CHAT_BEFORE) && text.contains(Pages.CHAT_AFTER), text);
        assertFalse(text.contains("NO CHAT"), text);
    }

    /** Presets: the lower half was empty and the figure tiny. The four cards fill the height and the panel shows a big sample. */
    @Test
    void thePresetsFillThePageWithABigSample() {
        FakeCosmetics fake = new FakeCosmetics(14);
        Sheet first = draw(fake, GuiState.of(Tab.PRESETS).withPresetSlot(0));
        int lastCard = first.placed().stream().filter(p -> p.id().startsWith("pre_") && !p.id().equals("pre_dir"))
                .mapToInt(Sheet.Placed::y).max().orElseThrow();
        assertTrue(lastCard + PresetsPage.CARD_H >= 228, "the last card ends at " + (lastCard + PresetsPage.CARD_H));
        assertTrue(ids(first).contains("sample_coroa_rei"), "the first cosmetic of the preset, big");
        assertTrue(ids(draw(fake, GuiState.of(Tab.PRESETS).withPresetSlot(1))).contains("sample_base"), "an empty preset shows the figure, big");
        String text = plain(first);
        assertTrue(text.contains("Coroa do Rei"), "the panel lists the preset's cosmetics: " + text);
    }

    /** Top with two players: the list was absent (an empty body) and the arrows hung under the podium. */
    @Test
    void aShortRankingShowsFreePlacesAndNoArrows() {
        FakeCosmetics fake = new FakeCosmetics(14);
        for (int size : new int[]{2, 3, 6}) {
            Sheet sheet = drawTop(fake, GuiState.of(Tab.TOP), FakeCosmetics.ranking(size, 1));
            assertSound(sheet, size + " players");
            assertTrue(ids(sheet).contains("top_lista_7"), size + " players: the list");
            String text = plain(sheet);
            assertTrue(text.contains("#10") && text.contains("Lugar livre"), size + " players: " + text);
            assertTrue(ids(sheet).stream().noneMatch(id -> id.startsWith("fl_")), size + " players: no arrows");
        }
        // a full list keeps its arrows
        assertTrue(ids(drawTop(fake, GuiState.of(Tab.TOP), FakeCosmetics.ranking(150, 8))).contains("fl_baixo_on"));
    }
}
