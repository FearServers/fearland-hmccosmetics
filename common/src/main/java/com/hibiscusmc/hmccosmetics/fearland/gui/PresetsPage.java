package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;
import br.fearland.paper.dialog.Widgets;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.PresetView;
import org.jetbrains.annotations.NotNull;

import java.util.List;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * Presets (CDR-10): four wardrobes side by side, each saved, empty or locked, with its actions below. Equipar and Salvar
 * (in an empty slot) act at once; Atualizar (overwrites) and Desbloquear (charges) ask first (CDR-16).
 */
final class PresetsPage {

    static final int CELL_X0 = 5;
    static final int CELL_STEP = 93;
    static final int CELL_W = 90;
    static final int ARM_Y = 23;
    static final int NAME_Y = 112;
    static final int BTN_Y = 131;
    static final int BTN_W = 80;
    static final int BTN_H = 16;
    static final int FOOT_Y = 169;

    private PresetsPage() {}

    static void draw(Painter p) {
        Sheet s = p.sheet;
        List<PresetView> presets = p.snap.presets();
        int shown = Math.min(4, presets.size());
        for (int i = 0; i < shown; i++) cell(p, presets.get(i), CELL_X0 + i * CELL_STEP);
        if (shown == 0) {
            s.centerAt(90, 5, 375, Texts.t("gui.presets.indisponivel"), F_DIM);
            return;
        }
        if (!Pages.notice(p, FOOT_Y, 5, 375)) {
            int unlocked = 0;
            for (PresetView v : presets) if (v.unlocked()) unlocked++;
            s.centerAt(FOOT_Y, 5, 375, Texts.t("gui.presets.rodape", unlocked), F_DIM);
        }
    }

    private static void cell(Painter p, PresetView v, int cx) {
        Sheet s = p.sheet;
        int x = cx + (CELL_W - BTN_W) / 2;
        s.base(cx, "v2_pn_pc");
        String state = !v.unlocked() ? "locked" : v.empty() ? "empty" : "saved";
        s.plateAt(ARM_Y, x, "v2_arm_" + state);
        if (state.equals("saved")) {
            // the first two cosmetics of the set, as their thumbnails, one over the other
            int shown = Math.min(2, v.cosmetics().size());
            for (int i = 0; i < shown; i++) {
                String id = v.cosmetics().get(i);
                s.pieceAt(shown == 1 ? ARM_Y + 25 : ARM_Y + 5 + i * 40, x, p.samples.pieces(), p.samples.cardId(id));
            }
        } else if (state.equals("empty")) {
            p.nameLines(ARM_Y + 36, x + 4, x + BTN_W - 4, Texts.t("gui.presets.vazio-dica"), F_DIM, 3);
        }
        s.centerAt(NAME_Y, x, x + BTN_W, TextWidth.fit(Texts.t("gui.presets.titulo", v.slot()), BTN_W, true), v.unlocked() ? F_TEXT_B : F_TEXT2);
        String info = !v.unlocked() ? Texts.t("gui.presets.bloqueado") : v.empty() ? Texts.t("gui.presets.vazio") : count(v.cosmetics().size());
        s.centerAt(NAME_Y + 9, x, x + BTN_W, TextWidth.fit(info, BTN_W, false), v.unlocked() && !v.empty() ? F_GREEN : F_DIM);
        int slot = v.slot();
        if (!v.unlocked()) {
            boolean can = v.price() >= 0 && p.snap.balance() >= v.price();
            if (v.price() >= 0) p.priceRight(BTN_Y + 1, x + BTN_W - 2, v.price(), can ? F_CASH : F_RED);
            Widgets.button(s, BTN_Y + 12, x, BTN_W, Widgets.Button.of(Widgets.Tone.DOURADO, BTN_H),
                    can ? Texts.t("gui.acao.desbloquear") : v.price() < 0 ? Texts.t("gui.motivo.nao-vende") : Texts.t("gui.motivo.sem-saldo-curto"),
                    can ? p.go(p.state.withConfirm(Confirm.unlock(slot, v.price()))) : null, null);
        } else if (v.empty()) {
            Widgets.button(s, BTN_Y, x, BTN_W, Widgets.Button.of(Widgets.Tone.VERDE, BTN_H), Texts.t("gui.acao.salvar"),
                    p.click(player -> p.actions.savePreset(player, p.state, slot)), p.tip(Texts.t("gui.presets.salvar-dica")));
        } else {
            Widgets.button(s, BTN_Y, x, BTN_W, Widgets.Button.of(Widgets.Tone.VERDE, BTN_H), Texts.t("gui.acao.equipar"),
                    p.click(player -> p.actions.applyPreset(player, p.state, slot)), p.tip(names(p, v)));
            Widgets.button(s, BTN_Y + 17, x, BTN_W, Widgets.Button.of(Widgets.Tone.NEUTRO, BTN_H), Texts.t("gui.acao.atualizar"),
                    p.go(p.state.withConfirm(Confirm.update(slot))), p.tip(Texts.t("gui.presets.atualizar-dica")));
        }
    }

    private static String count(int n) {
        return n == 1 ? Texts.t("gui.presets.contagem-um") : Texts.t("gui.presets.contagem", n);
    }

    /** The names of the preset's cosmetics, comma separated (the hover of Equipar). */
    private static @NotNull String names(@NotNull Painter p, @NotNull PresetView v) {
        java.util.List<String> names = new java.util.ArrayList<>();
        for (String id : v.cosmetics()) {
            CatalogEntry e = p.snap.known().get(id);
            names.add(e == null ? id : e.name());
        }
        return String.join(", ", names);
    }
}
