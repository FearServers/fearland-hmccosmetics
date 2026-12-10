package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;

import com.hibiscusmc.hmccosmetics.fearland.model.RankEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.object.ObjectContents;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * The Top (Hall da Fama): the podium 2 | 1 | 3, a vertical list up to #150 shown through a window navigated with the
 * arrows, the viewer's row highlighted, and an "A tua posição" bar when the viewer is past the tenth place.
 */
final class TopPage {

    /** Podium cards in display order, with their x. */
    private static final int[] PLACES = {2, 1, 3};
    private static final int[] PLACE_X = {7, 145, 283};

    static final int LIST_X = 7;
    static final int ROWS_X = 11;
    static final int ROW_H = 13;
    static final int ROWS_TOP = 132;
    static final int ARROW_Y = 118;
    static final int BAR_Y = 213;

    /** The advance of a player-head object (an 8-px sprite). Not verified in game. */
    static final int HEAD_ADVANCE = 8;

    private TopPage() {}

    static void draw(Painter p) {
        Sheet s = p.sheet;
        Ranking ranking = p.snap.ranking();

        s.artAt(47, 10, "top_coroa");
        p.text(48, 29, "HALL DA FAMA", F_GOLD_B);

        if (ranking == null || ranking.top().isEmpty()) {
            for (int i = 0; i < 3; i++) s.base(PLACE_X[i], "pod_vazio");
            for (int i = 0; i < 3; i++) emptyPodium(p, PLACE_X[i], PLACES[i]);
            s.centerAt(170, 11, 409, ranking == null ? "O ranking não está disponível de momento." : "Ainda ninguém desbloqueou cosméticos.", F_TEXT2);
            s.centerAt(182, 11, 409, ranking == null ? "Tenta outra vez dentro de instantes." : "Equipa-te na Coleção e volta cá.", F_DIM);
            return;
        }

        TopView view = TopView.of(ranking, p.state.topStart());
        s.rightAt(48, 200, 409, "Top " + Ranking.SIZE + " · " + ranking.ranked() + (ranking.ranked() == 1 ? " jogador" : " jogadores"), F_DIM);

        // podium
        for (int i = 0; i < 3; i++) {
            int place = PLACES[i];
            boolean has = view.podium().size() >= place;
            s.base(PLACE_X[i], has ? "pod_" + place : "pod_vazio");
            if (has) podium(p, PLACE_X[i], place, view.podium().get(place - 1), ranking);
            else emptyPodium(p, PLACE_X[i], place);
        }

        // list: a short ranking keeps the whole list, its empty places marked
        int free = view.canUp() || view.canDown() ? 0 : view.rowCount() - view.rows().size();
        if (!view.rows().isEmpty() || free > 0) {
            s.base(LIST_X, "top_lista_" + (view.rows().size() + free));
            if (view.highlight() >= 0) s.base(ROWS_X, "rk_eu_" + view.highlight());
            for (int i = 0; i < view.rows().size(); i++) row(p, view.rows().get(i), i, i == view.highlight(), ranking);
            for (int i = 0; i < free; i++) freeRow(p, 4 + view.listSize() + i, view.rows().size() + i);
        }
        if (view.canUp() || view.canDown()) arrows(p, view, ranking);

        if (view.bar()) bar(p, ranking);
    }

    private static String ordinal(int place) {
        return place + "º LUGAR";
    }

    private static void emptyPodium(Painter p, int x, int place) {
        p.sheet.centerAt(80, x + 32, x + 126, "—", DIM);
        p.sheet.centerAt(103, x + 4, x + 126, ordinal(place), DIM);
    }

    private static void podium(Painter p, int x, int place, RankEntry e, Ranking ranking) {
        Sheet s = p.sheet;
        boolean mine = ranking.viewer() != null && ranking.viewer().player().equals(e.player());
        // the first stands 9 px higher: its head and texts go one line up
        int up = place == 1 ? 9 : 0;
        s.component(8 - up / 9, x + 15, HEAD_ADVANCE, head(e.player()));
        p.text(72 - up, x + 34, TextWidth.fit(e.name(), 90, true), mine ? PURPLE.asBold() : TEXT_B);
        p.text(82 - up, x + 34, e.total() + (e.total() == 1 ? " cosmético" : " cosméticos"), place == 1 ? GOLD : TEXT2);
        s.centerAt(103, x + 4, x + 126, ordinal(place), place == 1 ? GOLD_B : TEXT2);
    }

    static @NotNull Component head(@NotNull UUID player) {
        return Component.object(ObjectContents.playerHead(player));
    }

    private static void row(Painter p, RankEntry e, int i, boolean mine, Ranking ranking) {
        Sheet s = p.sheet;
        int y = ROWS_TOP + 3 + i * ROW_H;
        Sheet.Style style = mine ? TEXT_B : TEXT;
        p.text(y, 14, "#" + e.rank(), mine ? GOLD_B : DIM);
        p.text(y, ROWS_X + 45, TextWidth.fit(e.name(), 170, mine), style);
        s.rightAt(y, 260, ROWS_X + 398 - 8, e.total() + (e.total() == 1 ? " cosmético" : " cosméticos"), mine ? TEXT : TEXT2);
    }

    private static void freeRow(Painter p, int rank, int i) {
        int y = ROWS_TOP + 3 + i * ROW_H;
        p.text(y, 14, "#" + rank, DIM);
        p.text(y, ROWS_X + 45, "Lugar livre", DIM);
    }

    private static void arrows(Painter p, TopView view, Ranking ranking) {
        Sheet s = p.sheet;
        int first = view.rows().isEmpty() ? 0 : view.rows().get(0).rank();
        int last = view.rows().isEmpty() ? 0 : view.rows().get(view.rows().size() - 1).rank();
        if (first > 0) p.text(119, ROWS_X, "Posições " + first + " a " + last + " de " + Math.min(Ranking.SIZE, ranking.top().size()), F_DIM);
        int[] xs = {351, 366, 381, 396};
        String[] ids = {"cima2", "cima", "baixo", "baixo2"};
        int rows = view.rowCount();
        int[] targets = {view.start() - rows, view.start() - 1, view.start() + 1, view.start() + rows};
        boolean[] on = {view.canUp(), view.canUp(), view.canDown(), view.canDown()};
        String[] tips = {"Subir uma página", "Subir", "Descer", "Descer uma página"};
        for (int i = 0; i < 4; i++) {
            s.artAt(ARROW_Y, xs[i], "fl_" + ids[i] + (on[i] ? "_on" : "_off"));
            if (on[i]) s.hit(ARROW_Y, xs[i], 11, 9, p.go(p.state.withTopStart(targets[i])), p.tip(tips[i]));
        }
    }

    private static void bar(Painter p, Ranking ranking) {
        Sheet s = p.sheet;
        RankEntry me = ranking.viewer();
        s.base(LIST_X, "top_barra");
        int y = BAR_Y + 5;
        s.component(BAR_Y / 9 + 1, LIST_X + 8, HEAD_ADVANCE, head(me.player()));
        p.text(y, 28, "A TUA POSIÇÃO", DIM);
        String total = me.total() + (me.total() == 1 ? " cosmético" : " cosméticos");
        if (me.rank() <= Ranking.SIZE) {
            p.text(y, 118, "#" + me.rank(), GOLD_B);
            p.text(y, 155, TextWidth.fit(me.name(), 130, true), TEXT_B);
            s.rightAt(y, 300, 397, total, TEXT2);
            s.hit(BAR_Y, LIST_X, 406, 18, p.go(p.state.withTopStart(TopView.centerStart(ranking))), p.tip("Ir para a tua posição"));
        } else {
            p.text(y, 118, "#" + me.rank() + " · fora do Top " + Ranking.SIZE, GOLD_B);
            s.rightAt(y, 300, 397, total, TEXT2);
        }
    }
}
