package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;
import br.fearland.paper.dialog.Widgets;

import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import org.jetbrains.annotations.NotNull;

import java.util.List;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * "Ver mais" (CDR-20): the one page of a cosmetic, opened from the Loja and from the Coleção. Voltar top left, the
 * balance top right, the enlarged demonstration on the left with the description under it, and on the right the name,
 * category, rarity, price or state, "Experimentar no jogo" and the main action of the state. It replaces the tab row;
 * the state keeps everything else, so Voltar is {@code withDetail(null)}.
 */
final class DetailPage {

    static final int LEFT_X = Pages.LEFT;
    static final int LEFT_W = 270;
    static final int RIGHT_X = 289;
    static final int RIGHT_W = 290;
    static final int PANEL_Y = Pages.TOP;
    static final int BACK_W = 90;

    private DetailPage() {}

    static void draw(@NotNull Painter p) {
        Sheet s = p.sheet;
        Card card = p.snap.detail();
        if (card == null) return;
        CatalogEntry e = card.entry();
        Widgets.button(s, Pages.TAB_Y, Pages.TABS_X, BACK_W, Widgets.Button.of(Widgets.Tone.NEUTRO, Pages.TAB_H), Texts.t("gui.acao.voltar"),
                p.go(p.state.withDetail(null)), p.hint("voltar"));
        int balanceX = Pages.balance(p);
        Pages.notice(p, Pages.TAB_Y + 5, Pages.TABS_X + BACK_W + 9, balanceX - 9, false);

        p.panel(LEFT_X, "v3_pn_dte");
        p.panel(RIGHT_X, "v3_pn_dtd");

        // left: the demonstration, then the description
        int cx = LEFT_X + (LEFT_W - 181) / 2;
        Pages.demo(p, e, cx, PANEL_Y + 9, 181, 90);
        int dy = PANEL_Y + 9 + 90 + 12;
        String description = e.description().isBlank() ? Texts.t("gui.detalhe.sem-descricao") : e.description();
        List<String> lines = TextWidth.lines(description, LEFT_W - 24, false, 6);
        for (int i = 0; i < lines.size(); i++) s.textAt(dy + i * 9, LEFT_X + 12, lines.get(i), e.description().isBlank() ? DIM : TEXT2);

        // right: who it is, what it costs, what to do
        int x = RIGHT_X + 12;
        int w = RIGHT_W - 24;
        int y = PANEL_Y + 12;
        List<String> name = TextWidth.lines(e.name(), w, true, 2);
        for (int i = 0; i < name.size(); i++) s.centerAt(y + i * 9, x, x + w, name.get(i), TEXT_B);
        y += name.size() * 9 + 6;
        s.centerAt(y, x, x + w, Texts.t("gui.detalhe.categoria", CollectionPage.categoryName(e.category())), DIM);
        y += 14;
        if (e.collection() != null) {
            String collection = p.snap.collections().getOrDefault(e.collection(), e.collection());
            s.centerAt(y, x, x + w, Texts.t("gui.detalhe.colecao", collection), DIM);
            y += 14;
        }
        p.rarity(y, x + (w - Painter.rarityWidth(s.art(), e.rarity())) / 2, e.rarity());
        y += 20;
        if (card.state() == OwnState.LOCKED && e.sold()) {
            String label = Texts.t("gui.loja.preco") + " ";
            int left = x + (w - br.fearland.paper.dialog.TextWidth.of(label) - Painter.priceWidth(e.price())) / 2;
            int w1 = s.textAt(y, left, label, TEXT2);
            p.price(y, left + w1, e.price(), p.snap.balance() >= e.price() ? CASH : RED);
        } else {
            s.centerAt(y, x, x + w, Pages.stateTitle(card.state()), card.state() == OwnState.LOCKED ? DIM : Pages.stateStyle(card.state()));
        }
        Pages.Action action = Pages.action(p, card);
        if (action.tone() == Widgets.Tone.OFF && action.hint() != null) {
            // a condition (special requirement): said in words, since a disabled button has no tooltip
            List<String> why = TextWidth.lines(action.hint(), w, false, 3);
            for (int i = 0; i < why.size(); i++) s.centerAt(y + 13 + i * 9, x, x + w, why.get(i), TEXT2);
        }
        Pages.previewButton(p, e, PANEL_Y + 171, x, w, 18, Texts.t("gui.acao.experimentar"));
        Pages.actionButton(p, action, PANEL_Y + 198, x, w, 18);
    }
}
