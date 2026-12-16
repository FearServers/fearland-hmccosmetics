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

    /** Podium slots in display order, their x, and the y and height of each showcase (the first is taller). */
    private static final int[] PLACES = {2, 1, 3};
    private static final int[] SHOW_X = {10, 203, 396};
    static final int SHOW_W = 183;
    private static final int[] TOP_Y = {0, 45, 54, 54};
    static final int LIST_Y = 135;
    /** The list's rows: a line every other one from here, 18 px each. */
    static final int ROW_Y = 144;
    static final int ROW_H = 18;
    static final int BAR_Y = 261;
    static final int BAR_W = 480;
    static final int BAR_H = 27;
    static final int BAR_LINE = BAR_Y / 9 + 1;
    static final int PAGER_W = 80;
    static final int PAGER_X = Pages.RIGHT - PAGER_W;
    static final int PORTRAIT_X = 8;
    static final int TEXT_W = 120;

    private TopPage() {}

    static void draw(Painter p) {
        Sheet s = p.sheet;
        Ranking ranking = p.snap.ranking();
        TopModel model = TopModel.of(ranking, p.state.topStart());
        p.panel(Pages.LEFT, "v3_pn_tlist");
        p.panel(Pages.LEFT, "v3_pn_tbar");
        for (int i = 0; i < 3; i++) {
            int place = PLACES[i];
            RankEntry e = model.podium().size() >= place ? model.podium().get(place - 1) : null;
            showcase(p, SHOW_X[i], place, e, ranking);
        }
        if (model.noData()) {
            s.centerAt(LIST_Y + 45, Pages.LEFT, Pages.RIGHT, ranking == null ? Texts.t("gui.top.indisponivel") : Texts.t("gui.top.sem-dados"), TEXT2);
            s.centerAt(LIST_Y + 63, Pages.LEFT, Pages.RIGHT, ranking == null ? Texts.t("gui.acao.tentar-de-novo") : Texts.t("gui.top.sem-dados-dica"), DIM);
        } else {
            for (int i = 0; i < model.rows().size(); i++) row(p, model.rows().get(i), i, i == model.highlight());
        }
        bar(p, model, ranking);
        pager(p, model);
    }

    private static void showcase(Painter p, int x, int place, @Nullable RankEntry e, @Nullable Ranking ranking) {
        Sheet s = p.sheet;
        int top = TOP_Y[place];
        s.base(x, "v3_tpv_" + place);
        Sheet.Style medal = place == 1 ? F_GOLD_B : F_TEXT_B;
        int tx = x + PORTRAIT_X + Widgets.PORTRAIT_3Q_W + 10;
        int air = place == 1 ? 4 : 0;
        s.textAt(top + 10 + air, tx, "#" + place, medal);
        if (e == null) {
            s.textAt(top + 26 + air, tx, TextWidth.fit(Texts.t("gui.top.livre"), TEXT_W, false), F_DIM);
            return;
        }
        int py = top + 3 + air;
        if (!Widgets.portraitAngled(s, py, x + PORTRAIT_X, p.skins.apply(e.player()))) {
            s.head((py + 30) / 9, x + PORTRAIT_X + (Widgets.PORTRAIT_3Q_W - Sheet.HEAD_ADVANCE) / 2, e.player()); // until the skin is ready
        }
        boolean mine = ranking != null && ranking.viewer() != null && ranking.viewer().player().equals(e.player());
        s.textAt(top + 24 + air, tx, TextWidth.fit(e.name(), TEXT_W, true), mine ? PURPLE_L.asBold() : F_TEXT_B);
        s.textAt(top + 39 + air, tx, Format.number(e.total()), place == 1 ? F_GOLD_B : F_TEXT_B);
        s.textAt(top + 50 + air, tx, TextWidth.fit(e.total() == 1 ? Texts.t("gui.top.cosmetico-palavra") : Texts.t("gui.top.cosmeticos-palavra"), TEXT_W, false), F_TEXT2);
        s.hit(top, x, SHOW_W, TOPS_H[place], p.go(p.state), p.hint("podio", place, e.name(), e.total()));
    }

    private static final int[] TOPS_H = {0, 81, 72, 72};

    /** The own highlight on a dark showcase: light lilac. */
    static final Sheet.Style PURPLE_L = Sheet.Style.of(net.kyori.adventure.text.format.TextColor.color(0xC9A2F5), true);

    private static void row(Painter p, RankEntry e, int i, boolean mine) {
        Sheet s = p.sheet;
        int line = (ROW_Y + i * ROW_H) / 9;
        s.text(line, 24, "#" + e.rank(), mine ? GOLD_B : DIM);
        s.head(line, 72, e.player());
        s.text(line, 90, TextWidth.fit(e.name(), 280, mine), mine ? PURPLE.asBold() : TEXT);
        s.right(line, 390, 560, e.total() == 1 ? Texts.t("gui.top.cosmetico") : Texts.t("gui.top.cosmeticos", e.total()), mine ? TEXT : TEXT2);
    }

    /**
     * The viewer's bar: always drawn and always clickable. Ranked inside the list it jumps to their page; otherwise it
     * only explains (the tooltip says how the place is earned).
     */
    private static void bar(Painter p, TopModel model, @Nullable Ranking ranking) {
        Sheet s = p.sheet;
        RankEntry me = ranking == null ? null : ranking.viewer();
        if (me == null) {
            s.textAt(BAR_Y + 9, 24, Texts.t("gui.top.sem-posicao"), TEXT_B);
            s.rightAt(BAR_Y + 9, 180, BAR_W, Texts.t("gui.top.sem-posicao-dica"), DIM);
            s.hit(BAR_Y, Pages.LEFT, BAR_W, BAR_H, p.go(p.state), p.hint("sem-posicao"));
            return;
        }
        int line = BAR_LINE;
        s.text(line, 24, "#" + me.rank(), GOLD_B);
        s.head(line, 72, me.player());
        s.text(line, 90, Texts.t("gui.top.posicao"), TEXT_B);
        String total = me.total() == 1 ? Texts.t("gui.top.cosmetico") : Texts.t("gui.top.cosmeticos", me.total());
        if (me.rank() > Ranking.SIZE) {
            s.centerAt(BAR_Y + 9, 200, 360, Texts.t("gui.top.fora-curto", Ranking.SIZE), DIM);
        }
        s.right(line, 370, BAR_W, total, TEXT2);
        // the whole bar answers: it jumps to the viewer's page when they are in the list, else it redraws with the explanation
        var go = model.ownPage() >= 0 ? p.go(p.state.withTopStart(model.ownPage())) : p.go(p.state);
        s.hit(BAR_Y, Pages.LEFT, BAR_W, BAR_H, go, model.ownPage() >= 0 ? p.hint("minha-posicao") : p.hint("minha-posicao-fora"));
    }

    private static void pager(Painter p, TopModel model) {
        if (model.pages() <= 1 && model.noData()) {
            Pages.pager(p, BAR_Y + 9, PAGER_X, PAGER_W, 1, 1, p.state, p.state);
            return;
        }
        Pages.pager(p, BAR_Y + 9, PAGER_X, PAGER_W, model.page() + 1, model.pages(),
                p.state.withTopStart(model.page() - 1), p.state.withTopStart(model.page() + 1));
    }
}
