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
 * balance top right, the enlarged showcase on the left with the description under it, and on the right the name,
 * category, rarity, price or state, "Experimentar no jogo" and the main action of the state. It replaces the tab row;
 * the state keeps everything else, so Voltar is {@code withDetail(null)}.
 */
final class DetailPage {

    static final int LEFT_X = 5;
    static final int LEFT_W = 175;
    static final int RIGHT_X = 183;
    static final int RIGHT_W = 192;
    static final int PANEL_Y = Pages.TOP;
    static final int BACK_W = 70;

    private DetailPage() {}

    static void draw(@NotNull Painter p) {
        Sheet s = p.sheet;
        Card card = p.snap.detail();
        if (card == null) return;
        CatalogEntry e = card.entry();
        Widgets.button(s, Pages.TAB_Y, Pages.LEFT, BACK_W, Widgets.Button.of(Widgets.Tone.NEUTRO, Pages.TAB_H), Texts.t("gui.acao.voltar"),
                p.go(p.state.withDetail(null)), p.hint("voltar"));
        int balanceX = Pages.balance(p, Pages.TAB_Y + 1, Pages.RIGHT);
        Pages.notice(p, Pages.TAB_Y + 4, Pages.LEFT + BACK_W + 6, balanceX - 6, false);

        s.base(LEFT_X, "v2_pn_dte");
        s.base(RIGHT_X, "v2_pn_dtd");

        // left: the showcase, then the description
        int cx = LEFT_X + (LEFT_W - 147) / 2;
        s.plateAt(PANEL_Y + 4, cx, "v2_vdest_" + e.rarity().id());
        Pages.demo(p, e, cx, PANEL_Y + 4, 147, 76);
        int dy = PANEL_Y + 4 + 76 + 8;
        String description = e.description().isBlank() ? Texts.t("gui.detalhe.sem-descricao") : e.description();
        List<String> lines = TextWidth.lines(description, LEFT_W - 16, false, 6);
        for (int i = 0; i < lines.size(); i++) s.textAt(dy + i * 9, LEFT_X + 8, lines.get(i), e.description().isBlank() ? DIM : TEXT2);

        // right: who it is, what it costs, what to do
        int x = RIGHT_X + 8;
        int w = RIGHT_W - 16;
        int y = PANEL_Y + 5;
        List<String> name = TextWidth.lines(e.name(), w, true, 2);
        for (int i = 0; i < name.size(); i++) s.textAt(y + i * 9, x, name.get(i), TEXT_B);
        y += name.size() * 9 + 3;
        s.textAt(y, x, Texts.t("gui.detalhe.categoria", CollectionPage.categoryName(e.category())), DIM);
        y += 12;
        p.rarity(y, x, e.rarity());
        y += 14;
        if (card.state() == OwnState.LOCKED && e.sold()) {
            int w1 = s.textAt(y, x, Texts.t("gui.loja.preco") + " ", TEXT2);
            p.price(y, x + w1, e.price(), p.snap.balance() >= e.price() ? CASH : RED);
        } else if (card.state() == OwnState.LOCKED) {
            s.textAt(y, x, Texts.t("gui.estado.bloqueado"), DIM);
        } else {
            s.textAt(y, x, Pages.stateTitle(card.state()), Pages.stateStyle(card.state()));
        }
        Pages.Action action = Pages.action(p, card);
        if (action.tone() == Widgets.Tone.OFF && action.hint() != null) {
            // a condition (special requirement): said in words, since a disabled button has no tooltip
            List<String> why = TextWidth.lines(action.hint(), w, false, 3);
            for (int i = 0; i < why.size(); i++) s.textAt(y + 13 + i * 9, x, why.get(i), TEXT2);
        }
        Pages.previewButton(p, e, PANEL_Y + 113, x, w, 16, Texts.t("gui.acao.experimentar"));
        Pages.actionButton(p, action, PANEL_Y + 133, x, w, 18);
    }
}
