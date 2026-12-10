package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;
import br.fearland.paper.dialog.Widgets;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.PresetView;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * Presets (CDR-10, CDR-22): four independent wardrobes side by side. A saved one shows every cosmetic of the set as its
 * miniature (when there are more than four, three miniatures and a "+N" tile whose tooltip names them all), an empty
 * one a plus sign and Salvar, a locked one is dimmed with a padlock and Desbloquear (the price is in the tooltip and in
 * the confirmation). Equipar and Salvar act at once; Atualizar (overwrites) and Desbloquear (charges) ask first.
 */
final class PresetsPage {

    static final int CELL_X0 = 5;
    static final int CELL_STEP = 93;
    static final int CELL_W = 90;
    static final int ARM_Y = Pages.TOP + 3;
    static final int ARM_W = 88;
    static final int ARM_H = 72;
    static final int NAME_Y = ARM_Y + ARM_H + 4;
    static final int BTN_Y = NAME_Y + 21;
    static final int BTN_W = 80;
    static final int BTN_H = 16;
    static final int FOOT_Y = 169;
    /** Miniatures in the showcase: 2 x 2, the fourth cell becomes "+N" when the set has more than four. */
    static final int GRID = 4;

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
        if (!Pages.notice(p, FOOT_Y, 5, 375, false)) {
            int unlocked = 0;
            for (PresetView v : presets) if (v.unlocked()) unlocked++;
            s.centerAt(FOOT_Y, 5, 375, Texts.t("gui.presets.rodape", unlocked), F_TEXT2);
        }
    }

    /** How many miniatures a set of {@code total} shows, and whether the last cell is "+N". */
    static int miniatures(int total) {
        return total > GRID ? GRID - 1 : total;
    }

    private static void cell(Painter p, PresetView v, int cx) {
        Sheet s = p.sheet;
        int x = cx + (CELL_W - BTN_W) / 2;
        int ax = cx + (CELL_W - ARM_W) / 2;
        s.base(cx, "v2_pn_pc");
        String state = !v.unlocked() ? "locked" : v.empty() ? "empty" : "saved";
        s.plateAt(ARM_Y, ax, "v2_arm2_" + state);
        if (state.equals("saved")) {
            int total = v.cosmetics().size();
            int thumbs = miniatures(total);
            for (int i = 0; i < thumbs; i++) {
                s.pieceAt(ARM_Y + 2 + (i / 2) * 35, ax + (i % 2) * SampleArt.THUMB_W, p.samples.pieces(), p.samples.thumbId(v.cosmetics().get(i)));
            }
            if (total > GRID) {
                int mx = ax + SampleArt.THUMB_W;
                int my = ARM_Y + 2 + 35;
                s.plateAt(my, mx, "v2_mais");
                s.centerAt(my + 13, mx, mx + SampleArt.THUMB_W, "+" + (total - thumbs), F_GOLD_B);
                s.hit(my, mx, SampleArt.THUMB_W, SampleArt.THUMB_H, p.go(p.state), p.tip(names(p, v)));
            }
        } else if (state.equals("locked")) {
            String tip = v.price() >= 0 ? Texts.t("gui.presets.bloqueado-dica", Widgets.cash(v.price())) : Texts.t("gui.motivo.nao-vende");
            s.hit(ARM_Y, ax, ARM_W, ARM_H, p.go(p.state), p.tip(tip));
        }
        s.centerAt(NAME_Y, x, x + BTN_W, TextWidth.fit(Texts.t("gui.presets.titulo", v.slot()), BTN_W, true), v.unlocked() ? TEXT_B : TEXT2);
        String info = !v.unlocked() ? Texts.t("gui.presets.bloqueado") : v.empty() ? Texts.t("gui.presets.vazio") : count(v.cosmetics().size());
        s.centerAt(NAME_Y + 9, x, x + BTN_W, TextWidth.fit(info, BTN_W, false), v.unlocked() && !v.empty() ? GREEN : DIM);
        int slot = v.slot();
        if (!v.unlocked()) {
            boolean can = v.price() >= 0 && p.snap.balance() >= v.price();
            if (v.price() >= 0) {
                int w = priceWidth(v.price());
                p.price(BTN_Y, x + (BTN_W - w) / 2, v.price(), can ? CASH : RED);
            }
            Widgets.button(s, BTN_Y + 11, x, BTN_W, Widgets.Button.of(Widgets.Tone.DOURADO, BTN_H),
                    can ? Texts.t("gui.acao.desbloquear") : v.price() < 0 ? Texts.t("gui.motivo.nao-vende") : Texts.t("gui.motivo.sem-saldo-curto"),
                    can ? p.go(p.state.withConfirm(Confirm.unlock(slot, v.price()))) : null, p.hint("desbloquear", slot, Widgets.cash(Math.max(0, v.price()))));
        } else if (v.empty()) {
            Widgets.button(s, BTN_Y, x, BTN_W, Widgets.Button.of(Widgets.Tone.VERDE, BTN_H), Texts.t("gui.acao.salvar"),
                    p.click(player -> p.actions.savePreset(player, p.state, slot)), p.hint("salvar", slot));
        } else {
            Widgets.button(s, BTN_Y, x, BTN_W, Widgets.Button.of(Widgets.Tone.VERDE, BTN_H), Texts.t("gui.acao.equipar"),
                    p.click(player -> p.actions.applyPreset(player, p.state, slot)), p.hint("preset-equipar", slot));
            Widgets.button(s, BTN_Y + 17, x, BTN_W, Widgets.Button.of(Widgets.Tone.NEUTRO, BTN_H), Texts.t("gui.acao.atualizar"),
                    p.go(p.state.withConfirm(Confirm.update(slot))), p.hint("atualizar", slot));
        }
    }

    private static String count(int n) {
        return n == 1 ? Texts.t("gui.presets.contagem-um") : Texts.t("gui.presets.contagem", n);
    }

    /** The names of the preset's cosmetics, one per line (the tooltip of "+N"). */
    private static @NotNull String names(@NotNull Painter p, @NotNull PresetView v) {
        List<String> names = new ArrayList<>();
        for (String id : v.cosmetics()) {
            CatalogEntry e = p.snap.known().get(id);
            names.add(e == null ? id : e.name());
        }
        return String.join("\n", names);
    }
}
