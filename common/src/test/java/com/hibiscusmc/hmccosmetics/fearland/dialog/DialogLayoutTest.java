package com.hibiscusmc.hmccosmetics.fearland.dialog;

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
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
        public void summon(@NotNull Player player) {}

        @Override
        public void dismiss(@NotNull Player player) {}
    };

    private static CosmeticView view(String id, Category category, String name, boolean unlocked, boolean equipped,
                                     boolean available, String requirement) {
        Kind kind = switch (category) {
            case EMOTES, EMOJIS -> Kind.USE;
            case MONTARIAS -> Kind.MOUNT;
            default -> Kind.EQUIP;
        };
        return new CosmeticView(id, category, kind, name, "Descrição curta de " + name, unlocked, equipped, available,
                requirement);
    }

    /** Every category with a mix of states; AURAS has {@code many} entries so it pages. */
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
        for (DialogView.Tab tab : DialogView.Tab.values()) assertTrue(ART.has(tab.icon()), tab.icon());
        for (String id : List.of("cos_selo", "r_quadro_1", "r_quadro_2", "r_quadro_3", "r_esq_1", "r_dir_3", "r_sublinha",
                "r_aba_azul_e", "r_aba_cinza_d", "r_fechar", "r_linha", "r_bt_verde_e", "r_bt_escuro_d", "r_pg_e",
                "r_ic_play", "r_ic_esq", "r_ic_dir", "r_tecla_1", "r_tecla_3", "r_alvo_1", "r_alvo_128")) {
            assertTrue(ART.has(id), id);
        }
        assertTrue(DialogView.Tab.values().length <= 4, "the /vip dialog keeps four tabs at most");
    }

    @Test
    void iconsOfTheRowsFitTheirBox() {
        for (Category category : Category.values()) {
            assertTrue(ART.width("cat_" + category.id()) <= 30);
            assertEquals(ART.width("cat_" + category.id()), ART.width("cat_" + category.id() + "_off"));
        }
    }

    @Test
    void allThirteenCategoriesRenderAcrossThePages() {
        DialogModel model = model(0, false, null);
        StringBuilder all = new StringBuilder();
        int pages = DialogPages.Paging.of(Category.values().length, 0).pages();
        assertEquals(3, pages);
        for (int page = 0; page < pages; page++) {
            Sheet sheet = render(DialogView.categories().page(page), model);
            assertFits(sheet);
            assertEquals(DialogPainter.height(3) / 9, sheet.lineCount(), "a paged list has the tallest frame");
            all.append(text(sheet));
        }
        for (Category category : Category.values()) {
            assertTrue(all.toString().contains(CONFIG.title(category)), CONFIG.title(category) + " is missing");
        }
        assertTrue(all.toString().contains("2/4 desbloqueados"), "counts are drawn");
        assertTrue(all.toString().contains("Abrir"));
    }

    @Test
    void aCategoryTheServerTurnsOffIsDrawnUnavailable() {
        Sheet sheet = render(DialogView.categories(), model(0, false, Category.AURAS));
        String text = text(sheet);
        assertTrue(text.contains("Indisponível aqui"));
        assertTrue(text.contains("Desligadas"));
        assertFits(sheet);
    }

    @Test
    void everyCategoryPageRendersAndFits() {
        DialogModel model = model(0, false, null);
        for (Category category : Category.values()) {
            Sheet sheet = render(DialogView.of(category), model);
            assertFits(sheet);
            String text = text(sheet);
            assertTrue(text.contains(CONFIG.title(category)), category + " heading");
            assertTrue(text.contains("Primeiro"), category + " row");
            assertTrue(text.contains("Voltar"), "the back button");
            assertTrue(text.contains("ATIVO") == (category != Category.EMOTES && category != Category.EMOJIS),
                    "the equipped badge, never on the action slots (" + category + ")");
        }
    }

    @Test
    void longNamesAreCutToTheirPanel() {
        Sheet sheet = render(DialogView.of(Category.PETS), model(0, false, null));
        assertFits(sheet);
        String text = text(sheet);
        assertFalse(text.contains(LONG), "the whole long name must not be drawn");
        assertTrue(text.contains("..."), "a cut name ends in ...");
    }

    @Test
    void lockedRowsSayWhatTheyNeed() {
        String text = text(render(DialogView.of(Category.COMBATE), model(0, false, null)));
        assertTrue(text.contains("Disponível para VIP"));
        assertTrue(text.contains("Bloqueado"));
        assertTrue(text.contains("Equipar"));
        assertTrue(text.contains("Remover"));
    }

    @Test
    void actionSlotsOfferUseAndMountsOfferMountOrDismount() {
        assertTrue(text(render(DialogView.of(Category.EMOTES), model(0, false, null))).contains("Usar"));
        String idle = text(render(DialogView.of(Category.MONTARIAS), model(0, false, null)));
        assertTrue(idle.contains("Montar"));
        assertFalse(idle.contains("Desmontar"));
        assertTrue(text(render(DialogView.of(Category.MONTARIAS), model(0, true, null))).contains("Desmontar"));
    }

    @Test
    void aLongCategoryPagesWithTheTallestFrame() {
        DialogModel model = model(12, false, null);
        for (int page = 0; page < 4; page++) {
            Sheet sheet = render(DialogView.of(Category.AURAS).page(page), model);
            assertFits(sheet);
            assertEquals(DialogPainter.height(3) / 9, sheet.lineCount());
            assertTrue(text(sheet).contains((page + 1) + "/4"), "pager of page " + page);
        }
        // a page past the end is the last page, not an error
        assertFits(render(DialogView.of(Category.AURAS).page(99), model));
    }

    @Test
    void shortListsUseSmallerFrames() {
        // 4 cosmetics: frame 2 (4 rows); 0: frame 1
        assertEquals(DialogPainter.height(2) / 9, render(DialogView.of(Category.PETS), model(0, false, null)).lineCount());
        assertEquals(DialogPainter.height(1) / 9, render(DialogView.of(Category.PETS),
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
        assertFits(render(DialogView.categories(), none));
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
    void categoriesAreFoundByIdOrByTitle() {
        assertEquals(Category.PASSOS, DialogCategories.find("passos", CONFIG));
        assertEquals(Category.PASSOS, DialogCategories.find("Sons de passos", CONFIG));
        assertEquals(Category.BALOES, DialogCategories.find("Balões", CONFIG));
        assertEquals(Category.RASTROS, DialogCategories.find("rastros e movimento", CONFIG));
        assertNull(DialogCategories.find("nada", CONFIG));
        assertNotNull(CONFIG.hint(Category.SPRAYS));
    }

    @Test
    void textIsPlainWhateverTheCatalogWrites() {
        assertEquals("Aura de Fogo", DialogText.plain("<gradient:red:gold><bold>Aura de Fogo</bold></gradient>"));
        assertEquals("Aura de Fogo", DialogText.plain("&6&lAura  de Fogo"));
        assertEquals("Fire aura", DialogText.prettify("fire-aura"));
    }
}
