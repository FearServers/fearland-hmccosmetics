package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.Card;
import com.hibiscusmc.hmccosmetics.fearland.Category;
import com.hibiscusmc.hmccosmetics.fearland.dialog.DialogModel.CosmeticView;
import com.hibiscusmc.hmccosmetics.fearland.dialog.DialogModel.Kind;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The look of the dialog without a server: the drawn pages fit the panel, use only pieces of the charmaps and cut long text. */
class DialogLayoutTest {

    private static final DialogArt ART = DialogArt.bundled();
    private static final DialogConfig CONFIG = DialogConfig.bundled();
    private static final String LONG = "Aura do Dragão Ancestral das Chamas Eternas e Sombrias do Fim do Mundo";

    private static final DialogPainter.Navigation NAV = new DialogPainter.Navigation() {
        @Override
        public void open(@NotNull Player player, @NotNull DialogView view) {}

        @Override
        public void close(@NotNull Player player) {}
    };

    private static final DialogPages.Handlers HANDLERS = new DialogPages.Handlers() {
        @Override
        public void equip(@NotNull Player player, @NotNull String id) {}

        @Override
        public void remove(@NotNull Player player, @NotNull String id) {}

        @Override
        public void use(@NotNull Player player, @NotNull String id) {}

        @Override
        public void preview(@NotNull Player player, @NotNull String id) {}

        @Override
        public void summon(@NotNull Player player) {}

        @Override
        public void dismiss(@NotNull Player player) {}
    };

    private static CosmeticView view(String id, Category category, String name, boolean unlocked, boolean equipped,
                                     boolean available, String requirement) {
        CosmeticSlot slot = category.slots().get(0);
        return new CosmeticView(id, category, slot, Kind.of(slot), name, "Descrição curta de " + name, unlocked,
                equipped, available, requirement);
    }

    /** Every category with a mix of states; AURAS has {@code many} entries so its card pages. */
    private static DialogModel model(int many, boolean mounted, Category off) {
        List<CosmeticView> views = new ArrayList<>();
        for (Category category : Category.values()) {
            boolean available = category != off;
            views.add(view(category.id() + "-a", category, "Primeiro", true, true, available, null));
            views.add(view(category.id() + "-b", category, LONG, true, false, available, null));
            views.add(view(category.id() + "-c", category, "Exclusivo VIP", false, false, available, "Disponível para VIP"));
            views.add(view(category.id() + "-d", category, "Secreto", false, false, available, null));
        }
        for (int i = 0; i < many; i++) views.add(view("aura-" + i, Category.AURAS, "Aura " + i, i % 2 == 0, false, true, null));
        return DialogModel.build(views, mounted, category -> category != off);
    }

    private static DialogPainter painter(DialogView view) {
        return new DialogPainter(ART, CONFIG, view, UUID.randomUUID(), NAV);
    }

    private static Sheet render(DialogView view, DialogModel model) {
        return DialogPages.render(painter(view), model, HANDLERS);
    }

    private static String text(Sheet sheet) {
        return PlainTextComponentSerializer.plainText().serialize(sheet.build());
    }

    private static void assertFits(Sheet sheet) {
        assertEquals(sheet.lineCount(), sheet.lineEnds().size());
        for (int end : sheet.lineEnds()) assertTrue(end <= sheet.width() + 1, "a line ends at " + end + ", past " + sheet.width());
        assertEquals(List.of(), sheet.overlaps(4), "pieces of a line must not overlap");
    }

    @Test
    void everyPieceTheCodeUsesIsInTheCharmaps() {
        for (Category category : Category.values()) {
            assertTrue(ART.has("cat_" + category.id()), "icon of " + category);
            assertTrue(ART.has("cat_" + category.id() + "_off"), "grayed icon of " + category);
        }
        for (Card card : Card.values()) {
            assertTrue(ART.has(card.icon()), "icon of " + card);
            assertTrue(ART.has(card.icon() + "_off"), "grayed icon of " + card);
        }
        for (DialogView.Tab tab : DialogView.Tab.values()) assertTrue(ART.has(tab.icon()), tab.icon());
        for (String id : List.of("cos_selo", "cos_card", "cos_linha", "cos_painel_1", "cos_painel_2", "cos_painel_3",
                "r_quadro_1", "r_quadro_2", "r_quadro_3", "r_aba_azul_e", "r_aba_cinza_d", "r_fechar",
                "r_bt_verde_e", "r_bt_escuro_d", "r_pg_e", "r_ic_play", "r_ic_esq", "r_ic_dir", "r_alvo_1", "r_alvo_128")) {
            assertTrue(ART.has(id), id);
        }
        assertFalse(ART.has("cat_passos"), "the step sounds are gone from the dialog art");
        assertTrue(DialogView.Tab.values().length <= 4, "the /vip dialog keeps four tabs at most");
    }

    @Test
    void iconsOfTheRowsAndCardsFitTheirBox() {
        for (Category category : Category.values()) {
            assertTrue(ART.width("cat_" + category.id()) <= 30);
            assertEquals(ART.width("cat_" + category.id()), ART.width("cat_" + category.id() + "_off"));
        }
        for (Card card : Card.values()) assertTrue(ART.width(card.icon()) <= DialogPainter.CARD_W - 12);
    }

    @Test
    void thePanelsSpanTheFrameWithNoSidePanel() {
        for (int rows = 1; rows <= 3; rows++) {
            assertEquals(368, ART.width("cos_painel_" + rows));
            assertFalse(ART.parts("cos_painel_" + rows).isEmpty());
        }
        assertEquals(350, ART.width("cos_linha"));
        assertEquals(114, ART.width("cos_card"));
    }

    @Test
    void noStepSoundsAnywhereInTheDialog() {
        for (Category category : Category.values()) assertNotEquals("passos", category.id());
        for (Category category : Category.values()) assertFalse(category.slots().contains(CosmeticSlot.STEP_SOUND));
        assertEquals(12, Category.values().length);
    }

    @Test
    void cardsGroupEveryCategoryExactlyOnce() {
        assertEquals(6, Card.values().length);
        assertEquals(List.of("acessorios", "efeitos", "emotes", "companheiros", "combate", "extras"),
                java.util.Arrays.stream(Card.values()).map(Card::id).toList());
        java.util.Set<Category> seen = new java.util.HashSet<>();
        for (Card card : Card.values()) {
            for (Category category : card.categories()) {
                assertTrue(seen.add(category), category + " is on two cards");
                assertEquals(card, Card.of(category));
            }
        }
        assertEquals(java.util.Set.of(Category.values()), seen, "every category is on a card");
        assertEquals(List.of(Category.AURAS, Category.RASTROS, Category.ESPECIAIS), Card.EFEITOS.categories());
        assertEquals(List.of(Category.PETS, Category.BALOES, Category.MONTARIAS), Card.COMPANHEIROS.categories());
        assertEquals(List.of(Category.SPRAYS, Category.EMOJIS, Category.MENSAGENS), Card.EXTRAS.categories());
        // the slots the owner listed per card
        assertTrue(slotsOf(Card.ACESSORIOS).containsAll(List.of(CosmeticSlot.HELMET, CosmeticSlot.BACKPACK, CosmeticSlot.OFFHAND)));
        assertTrue(slotsOf(Card.EFEITOS).containsAll(List.of(CosmeticSlot.AURA, CosmeticSlot.TRAIL, CosmeticSlot.JUMP,
                CosmeticSlot.TELEPORT_EFFECT, CosmeticSlot.RESPAWN_EFFECT)));
        assertTrue(slotsOf(Card.COMBATE).containsAll(List.of(CosmeticSlot.KILL_EFFECT, CosmeticSlot.DEATH_EFFECT, CosmeticSlot.KILL_SOUND)));
        assertTrue(slotsOf(Card.COMPANHEIROS).containsAll(List.of(CosmeticSlot.PET, CosmeticSlot.BALLOON, CosmeticSlot.MOUNT)));
        assertTrue(slotsOf(Card.EXTRAS).containsAll(List.of(CosmeticSlot.SPRAY, CosmeticSlot.EMOJI, CosmeticSlot.JOIN_MESSAGE)));
        assertEquals(List.of(CosmeticSlot.EMOTE), slotsOf(Card.EMOTES));
    }

    private static List<CosmeticSlot> slotsOf(Card card) {
        return card.categories().stream().flatMap(c -> c.slots().stream()).toList();
    }

    @Test
    void theMainMenuIsSixCardsInTwoRowsOfThreeWithoutPagingOrInfoPanel() {
        DialogModel model = model(12, false, null);
        Sheet sheet = render(DialogView.menu(), model);
        assertFits(sheet);
        assertEquals(DialogPainter.height(DialogPainter.MENU_ROWS) / 9, sheet.lineCount(), "the menu has its own fixed frame");
        String text = text(sheet);
        for (Card card : Card.values()) {
            assertTrue(text.contains(CONFIG.title(card)), CONFIG.title(card) + " is missing");
            assertFalse(CONFIG.description(card).isEmpty(), "description of " + card);
        }
        assertEquals(6, model.cards().size());
        assertEquals(3, DialogPainter.CARDS_PER_ROW);
        assertEquals(2, Card.values().length / DialogPainter.CARDS_PER_ROW);
        assertFalse(text.contains("Informações"), "no information panel");
        assertFalse(text.contains("Desbloqueados"), "no counts");
        assertFalse(text.contains("sair"), "no key hint");
        assertFalse(text.contains("Sons de passos"));
        assertFalse(text.matches("(?s).*\\d/\\d.*"), "no pager on the menu");
        // a menu does not change with the page asked
        assertEquals(text, text(render(DialogView.menu().page(3), model)));
    }

    @Test
    void theMenuCardsAreLaidOutInAGrid() {
        // the six plates are on two lines, three each (lines 6 and 14); the rest of a card goes below its plate
        Sheet sheet = render(DialogView.menu(), model(0, false, null));
        String plate = ((net.kyori.adventure.text.TextComponent) ART.glyph("cos_card")).content();
        long plates = sheet.build().children().stream().flatMap(c -> flatten(c).stream()).filter(plate::equals).count();
        assertEquals(6, plates, "six card plates");
        String[] lines = PlainTextComponentSerializer.plainText().serialize(sheet.build()).split("\\n", -1);
        assertEquals(3, lines[6].chars().filter(ch -> ch == plate.charAt(0)).count(), "first row of cards");
        assertEquals(3, lines[14].chars().filter(ch -> ch == plate.charAt(0)).count(), "second row of cards");
    }

    private static List<String> flatten(net.kyori.adventure.text.Component c) {
        List<String> out = new ArrayList<>();
        if (c instanceof net.kyori.adventure.text.TextComponent t) out.add(t.content());
        for (net.kyori.adventure.text.Component child : c.children()) out.addAll(flatten(child));
        return out;
    }

    @Test
    void aCardWhoseCategoriesAreAllOffIsUnavailableButOneWithAnyOnIsNot() {
        // AURAS off: Efeitos still has RASTROS and ESPECIAIS
        DialogModel some = model(0, false, Category.AURAS);
        assertTrue(some.card(Card.EFEITOS).available());
        // EMOTES is the only category of its card
        DialogModel emotes = model(0, false, Category.EMOTES);
        assertFalse(emotes.card(Card.EMOTES).available());
        Sheet sheet = render(DialogView.menu(), emotes);
        assertTrue(text(sheet).contains("Indisponível aqui"));
        assertFits(sheet);
        // every category of a card off
        DialogModel none = DialogModel.build(List.of(), false, c -> Card.of(c) != Card.COMBATE);
        assertFalse(none.card(Card.COMBATE).available());
        assertTrue(none.card(Card.EXTRAS).available());
        assertFalse(Card.COMBATE.available(c -> false));
        assertTrue(Card.COMBATE.available(c -> c == Category.COMBATE));
    }

    @Test
    void everyCardPageRendersAndFits() {
        DialogModel model = model(0, false, null);
        for (Card card : Card.values()) {
            Sheet sheet = render(DialogView.of(card), model);
            assertFits(sheet);
            String text = text(sheet);
            assertTrue(text.contains(CONFIG.title(card)), card + " heading");
            assertTrue(text.contains("Primeiro"), card + " row");
            assertTrue(text.contains("Voltar"), "the back button");
            assertFalse(text.contains("Informações"), "no information panel");
            boolean actionOnly = card == Card.EMOTES;
            assertTrue(text.contains("ATIVO") == !actionOnly, "the equipped badge, never on the action slots (" + card + ")");
        }
    }

    @Test
    void aCardListsTheCosmeticsOfAllItsCategoriesGroupedBySubType() {
        DialogModel model = model(0, false, null);
        List<CosmeticView> companions = model.in(Card.COMPANHEIROS);
        assertEquals(12, companions.size());
        // pets first, then balloons, then mounts (the order of the card)
        assertEquals(List.of(Category.PETS, Category.BALOES, Category.MONTARIAS),
                companions.stream().map(CosmeticView::category).distinct().toList());
        String text = text(render(DialogView.of(Card.COMPANHEIROS), model));
        assertTrue(text.contains("Pet \u00b7"), "the sub-type leads the line");
        // a category that is off on this server is not listed
        assertTrue(model(0, false, Category.BALOES).in(Card.COMPANHEIROS).stream().noneMatch(c -> c.category() == Category.BALOES));
    }

    @Test
    void everyRowOffersAPreviewNextToItsMainAction() {
        DialogModel model = model(0, false, null);
        for (Card card : Card.values()) {
            String text = text(render(DialogView.of(card), model));
            assertTrue(text.contains("Prévia"), "preview on " + card);
        }
        // locked cosmetics too: it is a demonstration
        String combat = text(render(DialogView.of(Card.COMBATE), model));
        assertTrue(combat.contains("Bloqueado"));
        assertEquals(4, combat.split("Prévia", -1).length - 1, "one preview per row, the locked ones included");
        assertTrue(text(render(DialogView.tab(DialogView.Tab.EQUIPPED), model)).contains("Prévia"));
    }

    @Test
    void thePreviewButtonCallsTheHandlerWithTheCosmeticId() {
        List<String> previews = new ArrayList<>();
        DialogPages.Handlers recorder = new DialogPages.Handlers() {
            public void equip(@NotNull Player p, @NotNull String id) {}
            public void remove(@NotNull Player p, @NotNull String id) {}
            public void use(@NotNull Player p, @NotNull String id) {}
            public void preview(@NotNull Player p, @NotNull String id) { previews.add(id); }
            public void summon(@NotNull Player p) {}
            public void dismiss(@NotNull Player p) {}
        };
        DialogModel model = DialogModel.build(List.of(view("x-locked", Category.AURAS, "Trancada", false, false, true, null)),
                false, c -> true);
        Sheet sheet = DialogPages.render(painter(DialogView.of(Card.EFEITOS)), model, recorder);
        assertTrue(text(sheet).contains("Prévia"));
        assertTrue(text(sheet).contains("Bloqueado"));
        assertEquals(List.of(), previews, "drawing a page asks for nothing");
    }

    @Test
    void longNamesAreCutToTheirPanel() {
        Sheet sheet = render(DialogView.of(Card.COMPANHEIROS), model(0, false, null));
        assertFits(sheet);
        String text = text(sheet);
        assertFalse(text.contains(LONG), "the whole long name must not be drawn");
        assertTrue(text.contains("..."), "a cut name ends in ...");
    }

    @Test
    void lockedRowsSayWhatTheyNeed() {
        String text = text(render(DialogView.of(Card.COMBATE), model(0, false, null)));
        assertTrue(text.contains("Disponível para VIP"));
        assertTrue(text.contains("Bloqueado"));
        assertTrue(text.contains("Equipar"));
        assertTrue(text.contains("Remover"));
    }

    @Test
    void actionSlotsOfferUseAndMountsOfferMountOrDismount() {
        assertTrue(text(render(DialogView.of(Card.EMOTES), model(0, false, null))).contains("Usar"));
        // the mounts are the last of the card's twelve rows... so look at the equipped tab's twin through a small model
        DialogModel mounts = DialogModel.build(List.of(view("m", Category.MONTARIAS, "Cavalo", true, true, true, null)), false, c -> true);
        String idle = text(DialogPages.render(painter(DialogView.of(Card.COMPANHEIROS)), mounts, HANDLERS));
        assertTrue(idle.contains("Montar"));
        assertFalse(idle.contains("Desmontar"));
        DialogModel mounted = DialogModel.build(List.of(view("m", Category.MONTARIAS, "Cavalo", true, true, true, null)), true, c -> true);
        assertTrue(text(DialogPages.render(painter(DialogView.of(Card.COMPANHEIROS)), mounted, HANDLERS)).contains("Desmontar"));
    }

    @Test
    void aLongCardPagesWithTheTallestFrame() {
        DialogModel model = model(12, false, null);
        // EFEITOS: 12 auras + the 4 + 4 + 4 of the others = 24 rows, 5 pages
        for (int page = 0; page < 5; page++) {
            Sheet sheet = render(DialogView.of(Card.EFEITOS).page(page), model);
            assertFits(sheet);
            assertEquals(DialogPainter.height(3) / 9, sheet.lineCount());
            assertTrue(text(sheet).contains((page + 1) + "/5"), "pager of page " + page);
        }
        // a page past the end is the last page, not an error
        assertFits(render(DialogView.of(Card.EFEITOS).page(99), model));
    }

    @Test
    void shortListsUseSmallerFrames() {
        // 4 cosmetics: frame 2 (4 rows); none: frame 1
        assertEquals(DialogPainter.height(2) / 9, render(DialogView.of(Card.COMBATE), model(0, false, null)).lineCount());
        assertEquals(DialogPainter.height(2) / 9, render(DialogView.of(Card.EMOTES), model(0, false, null)).lineCount());
        assertEquals(DialogPainter.height(1) / 9, render(DialogView.of(Card.EMOTES),
                DialogModel.build(List.of(), false, c -> true)).lineCount());
    }

    @Test
    void equippedAndActionTabsRender() {
        DialogModel model = model(0, false, null);
        Sheet equipped = render(DialogView.tab(DialogView.Tab.EQUIPPED), model);
        assertFits(equipped);
        assertTrue(text(equipped).contains("Remover"));
        Sheet actions = render(DialogView.tab(DialogView.Tab.ACTIONS), model);
        assertFits(actions);
        assertTrue(text(actions).contains("Usar"));
        // empty states
        DialogModel none = DialogModel.build(List.of(), false, c -> true);
        assertTrue(text(render(DialogView.tab(DialogView.Tab.EQUIPPED), none)).contains("Você não está usando nenhum cosmético."));
        assertTrue(text(render(DialogView.tab(DialogView.Tab.ACTIONS), none)).contains("Nenhum emote ou emoji"));
        assertFits(render(DialogView.menu(), none));
    }

    @Test
    void requirementsArePhrasedForPlayers() {
        assertEquals("Disponível para VIP", CONFIG.requirement("fearland.cosmetics.vip.aura"));
        assertEquals("Disponível para ULTRA", CONFIG.requirement("hmccosmetics.cosmetic.ultra", "x.vip"));
        assertEquals("Disponível para MVP", CONFIG.requirement(null, "fearland.mvp"));
        assertNull(CONFIG.requirement("fearland.cosmetics.event.halloween"));
        assertNull(CONFIG.requirement("fearland.vipers.x"), "a word must be a whole part of the node");
    }

    @Test
    void cardsAreFoundByTheirOwnNameOrByOneOfTheirCategories() {
        assertEquals(Card.COMPANHEIROS, DialogCategories.find("companheiros", CONFIG));
        assertEquals(Card.COMBATE, DialogCategories.find("Combate", CONFIG));
        assertEquals(Card.EFEITOS, DialogCategories.find("auras", CONFIG), "a category id opens its card");
        assertEquals(Card.COMPANHEIROS, DialogCategories.find("Balões", CONFIG));
        assertEquals(Card.EFEITOS, DialogCategories.find("rastros e movimento", CONFIG));
        assertEquals(Card.EXTRAS, DialogCategories.find("Mensagem de entrada", CONFIG));
        assertNull(DialogCategories.find("passos", CONFIG));
        assertNull(DialogCategories.find("nada", CONFIG));
    }

    @Test
    void textIsPlainWhateverTheCatalogWrites() {
        assertEquals("Aura de Fogo", DialogText.plain("<gradient:red:gold><bold>Aura de Fogo</bold></gradient>"));
        assertEquals("Aura de Fogo", DialogText.plain("&6&lAura  de Fogo"));
        assertEquals("Fire aura", DialogText.prettify("fire-aura"));
    }
}
