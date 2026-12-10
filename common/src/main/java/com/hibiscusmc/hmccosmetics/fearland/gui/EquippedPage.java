package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;
import br.fearland.paper.dialog.Widgets;

import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import org.jetbrains.annotations.NotNull;

import java.util.List;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * The Equipados view of the Coleção (CDR-21): the player as the others see them on the left, what they wear on the
 * right with a red Remover on each item (immediate, no confirmation, never a toggle) and Remover todos (confirmed).
 * Removing never touches ownership, purchases or presets.
 */
final class EquippedPage {

    static final int ROWS = 3;
    static final int ROW_H = 38;
    static final int LEFT_X = 5;
    static final int LEFT_W = 130;
    static final int RIGHT_X = 138;
    static final int RIGHT_W = 237;
    static final int ROWS_Y = Pages.TOP + 15;
    static final int FOOT_Y = Pages.TOP + 133;
    static final int REMOVE_W = 60;

    private EquippedPage() {}

    static int pageCount(@NotNull Snapshot snap) {
        return Math.max(1, (snap.equipped().size() + ROWS - 1) / ROWS);
    }

    static int page(@NotNull Snapshot snap, @NotNull GuiState state) {
        return Math.min(state.equippedPage(), pageCount(snap) - 1);
    }

    static void draw(Painter p) {
        Sheet s = p.sheet;
        Snapshot snap = p.snap;
        s.base(LEFT_X, "v2_pn_eqe");
        s.base(RIGHT_X, "v2_pn_eqd");
        int n = snap.equipped().size();

        // left: the player, and the way back
        s.centerAt(Pages.TOP + 4, LEFT_X + 4, LEFT_X + LEFT_W - 4, Texts.t("gui.colecao.equipados", n), TEXT_B);
        int px = LEFT_X + (LEFT_W - Widgets.PORTRAIT_3Q_W) / 2;
        int py = Pages.TOP + 17;
        if (!Widgets.portraitAngled(s, py, px, p.skins.apply(p.owner))) {
            s.head(py / 9 + 2, LEFT_X + LEFT_W / 2 - Sheet.HEAD_ADVANCE / 2, p.owner); // until the skin is ready: the head
        }
        String nick = snap.nick() == null ? "" : snap.nick();
        s.centerAt(py + Widgets.PORTRAIT_3Q_H + 5, LEFT_X + 4, LEFT_X + LEFT_W - 4, TextWidth.fit(nick, LEFT_W - 8, false), TEXT);
        Widgets.button(s, Pages.TOP + 130, LEFT_X + 5, LEFT_W - 10, Widgets.Button.of(Widgets.Tone.NEUTRO, 16),
                Texts.t("gui.acao.voltar-categorias"), p.go(p.state.withEquipped(false)), p.hint("voltar-categorias"));

        // right: the list
        int x = RIGHT_X + 8;
        s.textAt(Pages.TOP + 4, x, Texts.t("gui.equipados.titulo"), TEXT_B);
        if (!Pages.notice(p, Pages.TOP + 4, x + 60, RIGHT_X + RIGHT_W - 8)) {
            s.rightAt(Pages.TOP + 4, x + 60, RIGHT_X + RIGHT_W - 8, n == 1 ? Texts.t("gui.top.cosmetico") : Texts.t("gui.top.cosmeticos", n), DIM);
        }
        if (n == 0) {
            s.centerAt(Pages.TOP + 60, RIGHT_X + 4, RIGHT_X + RIGHT_W - 4, Texts.t("gui.equipados.vazio"), TEXT2);
            s.centerAt(Pages.TOP + 71, RIGHT_X + 4, RIGHT_X + RIGHT_W - 4, Texts.t("gui.equipados.vazio-dica"), DIM);
            return;
        }
        int page = page(snap, p.state);
        List<Card> shown = snap.equipped().subList(page * ROWS, Math.min(n, page * ROWS + ROWS));
        for (int i = 0; i < shown.size(); i++) row(p, shown.get(i), ROWS_Y + i * ROW_H, x);
        if (n > ROWS) {
            Widgets.pager(s, FOOT_Y + 5, x, 72, page + 1, pageCount(snap), p.go(p.state.withEquippedPage(page - 1)), p.go(p.state.withEquippedPage(page + 1)));
        }
        Widgets.button(s, FOOT_Y + 5, RIGHT_X + RIGHT_W - 8 - 104, 104, Widgets.Button.of(Widgets.Tone.VERMELHO, 16), Texts.t("gui.acao.remover-todos"),
                p.go(p.state.withConfirm(Confirm.unequipAll())), p.hint("remover-todos", n));
    }

    private static void row(Painter p, Card card, int y, int x) {
        Sheet s = p.sheet;
        CatalogEntry e = card.entry();
        s.pieceAt(y + 1, x, p.samples.pieces(), p.samples.thumbId(e.id()));
        int tx = x + SampleArt.THUMB_W + 8;
        int right = RIGHT_X + RIGHT_W - 8 - REMOVE_W - 6;
        s.textAt(y + 5, tx, TextWidth.fit(e.name(), right - tx, true), TEXT_B);
        s.textAt(y + 15, tx, CollectionPage.categoryName(e.category()), DIM);
        p.rarity(y + 24, tx, e.rarity());
        String id = e.id();
        Widgets.button(s, y + 10, RIGHT_X + RIGHT_W - 8 - REMOVE_W, REMOVE_W, Widgets.Button.of(Widgets.Tone.VERMELHO, 14), Texts.t("gui.acao.remover"),
                p.click(player -> p.actions.unequip(player, p.state, id)), p.hint("remover-item"));
        Widgets.rule(s, y + ROW_H - 3, x, RIGHT_W - 16, 0xA2A2A2);
    }
}
