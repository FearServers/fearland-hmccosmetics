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
 * The Top (CDR-11): the podium 2 | 1 | 3 on gold, silver and bronze pedestals with the players' native heads (8 x 8,
 * the largest the client draws), the list from #4 in pages of six, and the viewer's own bar, always there and
 * clickable to jump to the page that holds them. A native head sits on a line top, so the rows of the page are
 * lines of 9 px.
 */
final class TopPage {

    /** Podium slots in display order, the x of their centers, and the line each head sits on (the pedestal tops are 65, 75, 81). */
    private static final int[] PLACES = {2, 1, 3};
    private static final int[] CENTER = {66, 190, 314};
    private static final int PED_BASE = 93;
    static final int[] PED_H = {0, 28, 18, 12};
    static final int LIST_Y = 99;
    static final int ROW_H = 9;
    static final int BAR_Y = 156;
    static final int BAR_LINE = 18;
    static final int PAGER_W = 67;

    private TopPage() {}

    static void draw(Painter p) {
        Sheet s = p.sheet;
        Ranking ranking = p.snap.ranking();
        TopModel model = TopModel.of(ranking, p.state.topStart());
        s.base(5, "v2_pn_tpod");
        s.base(5, "v2_pn_tlist");
        s.base(5, "v2_pn_tbar");
        if (!Pages.notice(p, 25, 11, 195)) s.textAt(25, 11, Texts.t("gui.top.titulo"), F_GOLD_B);
        if (ranking != null && !ranking.top().isEmpty()) {
            s.rightAt(25, 200, 369, Texts.t("gui.top.jogadores", Math.min(Ranking.SIZE, ranking.ranked()), ranking.ranked()), F_DIM);
        }
        for (int i = 0; i < 3; i++) {
            int place = PLACES[i];
            RankEntry e = model.podium().size() >= place ? model.podium().get(place - 1) : null;
            pedestal(p, CENTER[i], place, e, ranking);
        }
        if (model.noData()) {
            s.centerAt(LIST_Y + 14, 5, 375, ranking == null ? Texts.t("gui.top.indisponivel") : Texts.t("gui.top.sem-dados"), F_TEXT2);
            s.centerAt(LIST_Y + 25, 5, 375, ranking == null ? Texts.t("gui.acao.tentar-de-novo") : Texts.t("gui.top.sem-dados-dica"), F_DIM);
        } else {
            for (int i = 0; i < model.rows().size(); i++) row(p, model.rows().get(i), i, i == model.highlight());
        }
        bar(p, model, ranking);
        pager(p, model);
    }

    private static void pedestal(Painter p, int cx, int place, @Nullable RankEntry e, @Nullable Ranking ranking) {
        Sheet s = p.sheet;
        int h = PED_H[place];
        int top = PED_BASE - h;
        s.plateAt(top, cx - 48, "v2_ped_" + place);
        s.centerAt(top + 4 + (h - 12) / 2 + (h < 18 ? 1 : 0), cx - 24, cx + 24, "#" + place, place == 1 ? F_GOLD_B : F_TEXT_B);
        int line = (top - 20) / 9; // the nick's line: a head sits on a line top
        if (e == null) {
            s.centerAt(line * 9 + 4, cx - 60, cx + 60, "—", F_DIM);
            return;
        }
        boolean mine = ranking != null && ranking.viewer() != null && ranking.viewer().player().equals(e.player());
        String nick = TextWidth.fit(e.name(), 90, true);
        int w = Sheet.HEAD_ADVANCE + 3 + TextWidth.visible(nick, true);
        int x = cx - w / 2;
        s.head(line, x, e.player());
        s.text(line, x + Sheet.HEAD_ADVANCE + 3, nick, mine ? PURPLE_L.asBold() : F_TEXT_B);
        String count = e.total() == 1 ? Texts.t("gui.top.cosmetico") : Texts.t("gui.top.cosmeticos", e.total());
        s.center(line + 1, cx - 60, cx + 60, count, place == 1 ? F_GOLD : F_TEXT2);
    }

    static final Sheet.Style PURPLE_L = Sheet.Style.of(net.kyori.adventure.text.format.TextColor.color(0xC9A2F5), true);

    private static void row(Painter p, RankEntry e, int i, boolean mine) {
        Sheet s = p.sheet;
        int line = LIST_Y / 9 + i;
        s.text(line, 12, "#" + e.rank(), mine ? F_GOLD_B : F_DIM);
        s.head(line, 44, e.player());
        s.text(line, 56, TextWidth.fit(e.name(), 170, mine), mine ? PURPLE_L.asBold() : F_TEXT);
        s.right(line, 240, 369, e.total() == 1 ? Texts.t("gui.top.cosmetico") : Texts.t("gui.top.cosmeticos", e.total()), mine ? F_TEXT : F_TEXT2);
    }

    private static void bar(Painter p, TopModel model, @Nullable Ranking ranking) {
        Sheet s = p.sheet;
        RankEntry me = ranking == null ? null : ranking.viewer();
        if (me == null) {
            s.textAt(BAR_Y + 4, 12, Texts.t("gui.top.sem-posicao"), F_TEXT_B);
            s.rightAt(BAR_Y + 4, 100, 298, Texts.t("gui.top.sem-posicao-dica"), F_DIM);
            return;
        }
        int line = BAR_LINE;
        s.text(line, 12, me.rank() <= Ranking.SIZE ? "#" + me.rank() : "#" + me.rank(), F_GOLD_B);
        s.head(line, 44, me.player());
        s.text(line, 56, Texts.t("gui.top.posicao"), F_TEXT_B);
        String total = me.total() == 1 ? Texts.t("gui.top.cosmetico") : Texts.t("gui.top.cosmeticos", me.total());
        if (me.rank() > Ranking.SIZE) {
            s.centerAt(BAR_Y + 4, 118, 204, Texts.t("gui.top.fora-curto", Ranking.SIZE), F_DIM);
        }
        s.right(line, 204, 298, total, F_TEXT2);
        // the whole bar jumps to the viewer's page when they are in the list
        if (model.ownPage() >= 0) {
            s.hit(BAR_Y, 5, 300, 16, p.go(p.state.withTopStart(model.ownPage())), p.tip(Texts.t("gui.top.ir")));
        }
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
