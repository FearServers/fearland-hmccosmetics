package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;
import br.fearland.paper.dialog.Widgets;

import com.hibiscusmc.hmccosmetics.fearland.model.RankEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * The Top (CDR-22): three independent showcases (2nd left, 1st in the middle and taller, 3rd right; silver, gold and
 * bronze) with the player's portrait (the skin system of the VIP dialogs, the head until the skin is ready), nick,
 * number of cosmetics and place; the list from #4 in pages of six on the light panel of the VIP history; and the
 * viewer's own bar, always there and clickable. The ranking counts acquisitions, never the access of the Coleção.
 */
final class TopPage {

    /** Podium slots in display order, the x of their centers, and the y the showcase starts at (the first is taller). */
    private static final int[] PLACES = {2, 1, 3};
    private static final int[] CENTER = {65, 190, 315};
    private static final int[] TOP_Y = {0, 21, 25, 25};
    static final int LIST_Y = 99;
    static final int ROW_H = 9;
    static final int BAR_Y = 156;
    static final int BAR_LINE = 18;
    static final int PAGER_W = 67;
    static final int PORTRAIT_X = 6;
    static final int TEXT_W = 66;

    private TopPage() {}

    static void draw(Painter p) {
        Sheet s = p.sheet;
        Ranking ranking = p.snap.ranking();
        TopModel model = TopModel.of(ranking, p.state.topStart());
        s.base(5, "v2_pn_tlist");
        s.base(5, "v2_pn_tbar");
        for (int i = 0; i < 3; i++) {
            int place = PLACES[i];
            RankEntry e = model.podium().size() >= place ? model.podium().get(place - 1) : null;
            showcase(p, CENTER[i] - 60, place, e, ranking);
        }
        if (model.noData()) {
            s.centerAt(LIST_Y + 14, 5, 375, ranking == null ? Texts.t("gui.top.indisponivel") : Texts.t("gui.top.sem-dados"), TEXT2);
            s.centerAt(LIST_Y + 25, 5, 375, ranking == null ? Texts.t("gui.acao.tentar-de-novo") : Texts.t("gui.top.sem-dados-dica"), DIM);
        } else {
            for (int i = 0; i < model.rows().size(); i++) row(p, model.rows().get(i), i, i == model.highlight());
        }
        bar(p, model, ranking);
        pager(p, model);
    }

    private static void showcase(Painter p, int x, int place, @Nullable RankEntry e, @Nullable Ranking ranking) {
        Sheet s = p.sheet;
        int top = TOP_Y[place];
        s.base(x, "v2_tpv_" + place);
        Sheet.Style medal = place == 1 ? F_GOLD_B : F_TEXT_B;
        int tx = x + PORTRAIT_X + Widgets.PORTRAIT_3Q_W + 6;
        s.textAt(top + 8, tx, "#" + place, medal);
        if (e == null) {
            s.textAt(top + 22, tx, TextWidth.fit(Texts.t("gui.top.livre"), TEXT_W, false), F_DIM);
            return;
        }
        int py = top + 2;
        if (!Widgets.portraitAngled(s, py, x + PORTRAIT_X, p.skins.apply(e.player()))) {
            s.head((py + 30) / 9, x + PORTRAIT_X + (Widgets.PORTRAIT_3Q_W - Sheet.HEAD_ADVANCE) / 2, e.player()); // until the skin is ready
        }
        boolean mine = ranking != null && ranking.viewer() != null && ranking.viewer().player().equals(e.player());
        s.textAt(top + 20, tx, TextWidth.fit(e.name(), TEXT_W, true), mine ? PURPLE_L.asBold() : F_TEXT_B);
        s.textAt(top + 33, tx, Format.number(e.total()), place == 1 ? F_GOLD_B : F_TEXT_B);
        s.textAt(top + 43, tx, TextWidth.fit(e.total() == 1 ? Texts.t("gui.top.cosmetico-palavra") : Texts.t("gui.top.cosmeticos-palavra"), TEXT_W, false), F_TEXT2);
        s.hit(top, x, 120, TOPS_H[place], p.go(p.state), p.hint("podio", place, e.name(), e.total()));
    }

    private static final int[] TOPS_H = {0, 74, 70, 70};

    /** The own highlight on a dark showcase: light lilac. */
    static final Sheet.Style PURPLE_L = Sheet.Style.of(net.kyori.adventure.text.format.TextColor.color(0xC9A2F5), true);

    private static void row(Painter p, RankEntry e, int i, boolean mine) {
        Sheet s = p.sheet;
        int line = LIST_Y / 9 + i;
        s.text(line, 12, "#" + e.rank(), mine ? GOLD_B : DIM);
        s.head(line, 44, e.player());
        s.text(line, 56, TextWidth.fit(e.name(), 170, mine), mine ? PURPLE.asBold() : TEXT);
        s.right(line, 240, 369, e.total() == 1 ? Texts.t("gui.top.cosmetico") : Texts.t("gui.top.cosmeticos", e.total()), mine ? TEXT : TEXT2);
    }

    /**
     * The viewer's bar: always drawn and always clickable. Ranked inside the list it jumps to their page; otherwise it
     * only explains (the tooltip says how the place is earned).
     */
    private static void bar(Painter p, TopModel model, @Nullable Ranking ranking) {
        Sheet s = p.sheet;
        RankEntry me = ranking == null ? null : ranking.viewer();
        if (me == null) {
            s.textAt(BAR_Y + 4, 12, Texts.t("gui.top.sem-posicao"), TEXT_B);
            s.rightAt(BAR_Y + 4, 100, 298, Texts.t("gui.top.sem-posicao-dica"), DIM);
            s.hit(BAR_Y, 5, 300, 16, p.go(p.state), p.hint("sem-posicao"));
            return;
        }
        int line = BAR_LINE;
        s.text(line, 12, "#" + me.rank(), GOLD_B);
        s.head(line, 44, me.player());
        s.text(line, 56, Texts.t("gui.top.posicao"), TEXT_B);
        String total = me.total() == 1 ? Texts.t("gui.top.cosmetico") : Texts.t("gui.top.cosmeticos", me.total());
        if (me.rank() > Ranking.SIZE) {
            s.centerAt(BAR_Y + 4, 118, 204, Texts.t("gui.top.fora-curto", Ranking.SIZE), DIM);
        }
        s.right(line, 204, 298, total, TEXT2);
        // the whole bar answers: it jumps to the viewer's page when they are in the list, else it redraws with the explanation
        var go = model.ownPage() >= 0 ? p.go(p.state.withTopStart(model.ownPage())) : p.go(p.state);
        s.hit(BAR_Y, 5, 300, 16, go, model.ownPage() >= 0 ? p.hint("minha-posicao") : p.hint("minha-posicao-fora"));
    }

    private static void pager(Painter p, TopModel model) {
        if (model.pages() <= 1 && model.noData()) {
            Widgets.pager(p.sheet, BAR_Y, 308, PAGER_W, 1, 1, null, null);
            return;
        }
        Widgets.pager(p.sheet, BAR_Y, 308, PAGER_W, model.page() + 1, model.pages(),
                model.canPrev() ? p.go(p.state.withTopStart(model.page() - 1)) : null,
                model.canNext() ? p.go(p.state.withTopStart(model.page() + 1)) : null);
    }
}
