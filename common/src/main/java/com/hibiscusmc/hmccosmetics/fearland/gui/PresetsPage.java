package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.PresetView;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * Presets: four cards (two free, two bought once), a counter, and a compact panel for the one selected with its
 * actions (EQUIPAR and GUARDAR ATUAL, or DESBLOQUEAR).
 */
final class PresetsPage {

    static final int CARD_X = 7;
    static final int CARD_Y0 = 57;
    static final int CARD_STEP = 45;
    static final int CARD_H = 39;
    static final int RIGHT_X = 283;

    private PresetsPage() {}

    static void draw(Painter p) {
        Sheet s = p.sheet;
        List<PresetView> presets = p.snap.presets();
        int shown = Math.min(4, presets.size());
        int sel = shown == 0 ? -1 : Math.min(Math.max(p.state.presetSlot(), 0), shown - 1);
        PresetView current = sel < 0 ? null : presets.get(sel);

        s.base(RIGHT_X, "pre_dir");
        s.base(RIGHT_X + 10, "amo_pre");

        int unlocked = 0;
        for (PresetView v : presets) if (v.unlocked()) unlocked++;
        p.text(47, 11, "OS TEUS PRESETS", F_DIM);
        s.rightAt(47, 200, 275, unlocked + " / 4", F_GOLD);

        for (int i = 0; i < shown; i++) card(p, presets.get(i), i, i == sel);
        if (shown == 0) s.centerAt(120, CARD_X + 4, CARD_X + 268, "Os presets não estão disponíveis.", F_DIM);

        detail(p, current);
    }

    private static void card(Painter p, PresetView v, int i, boolean selected) {
        Sheet s = p.sheet;
        int y = CARD_Y0 + i * CARD_STEP;
        s.plateAt(y, CARD_X, "pre_" + (selected ? "s" : "n") + "_" + (v.unlocked() ? "livre" : "bloq"));
        int tx = CARD_X + 40;
        p.text(y + 6, tx, TextWidth.fit(v.name(), 200, true), v.unlocked() ? TEXT_B : TEXT2);
        if (!v.unlocked()) {
            p.text(y + 16, tx, "Desbloqueia por", DIM);
            p.price(y + 16, tx + TextWidth.of("Desbloqueia por ", false), v.price(), p.snap.balance() >= v.price() ? CASH : RED);
            p.text(y + 26, tx, "Pagamento único, fica teu", DIM);
        } else if (v.empty()) {
            p.text(y + 16, tx, "Vazio", TEXT2);
            p.text(y + 26, tx, "Guarda o que tens equipado", DIM);
        } else {
            int n = v.cosmetics().size();
            p.text(y + 16, tx, n + (n == 1 ? " cosmético" : " cosméticos"), TEXT2);
            p.text(y + 26, tx, TextWidth.fit(names(p, v), 214, false), DIM);
        }

        s.hit(y, CARD_X, 272, CARD_H, p.go(p.state.withPresetSlot(i)), p.tip(v.name()));
    }

    /** The names of the preset's cosmetics, comma separated. */
    private static @NotNull String names(@NotNull Painter p, @NotNull PresetView v) {
        List<String> names = new ArrayList<>();
        for (String id : v.cosmetics()) {
            CatalogEntry e = p.snap.known().get(id);
            names.add(e == null ? id : e.name());
        }
        return String.join(", ", names);
    }

    // The right panel: the preset worn, big (the figure when it is empty or locked), its name, state and contents, and
    // its actions at the foot.
    private static void detail(Painter p, PresetView v) {
        Sheet s = p.sheet;
        int x = RIGHT_X + 8;
        boolean worn = v != null && v.unlocked() && !v.cosmetics().isEmpty();
        s.pieceAt(63, RIGHT_X + 13, p.samples.pieces(), worn ? p.samples.sampleId(v.cosmetics().get(0)) : "sample_base");
        if (v == null) return;
        p.text(142, x, TextWidth.fit(v.name(), 114, true), TEXT_B);
        if (!v.unlocked()) {
            p.text(152, x, "Bloqueado", DIM);
            List<String> about = TextWidth.lines("Mais um visual guardado, para trocar com um clique.", 114, false, 3);
            for (int i = 0; i < about.size(); i++) p.text(163 + i * 9, x, about.get(i), DIM);
            // The price has its own line, as in the shop: with it the label would not fit in the button.
            int w = s.textAt(203, x, "Preço ", TEXT2);
            p.price(203, x + w, v.price(), p.snap.balance() >= v.price() ? CASH : RED);
            p.button(216, x, 114, p.snap.balance() >= v.price() ? "verde" : "off", "DESBLOQUEAR", -1,
                    p.click(player -> p.actions.unlockPreset(player, p.state, v.slot())), null);
            return;
        }
        int n = v.cosmetics().size();
        p.text(152, x, v.empty() ? "Preset vazio" : n + (n == 1 ? " cosmético" : " cosméticos"), TEXT2);
        List<String> lines = new ArrayList<>();
        for (String id : v.cosmetics()) {
            CatalogEntry e = p.snap.known().get(id);
            lines.add(TextWidth.fit(e == null ? id : e.name(), 114, false));
        }
        if (lines.isEmpty()) lines.addAll(TextWidth.lines("Equipa cosméticos e guarda-os aqui.", 114, false, 2));
        int rows = Math.min(lines.size(), 4);
        for (int i = 0; i < rows; i++) {
            String line = i == 3 && lines.size() > 4 ? "+" + (lines.size() - 3) + " cosméticos" : lines.get(i);
            p.text(163 + i * 9, x, line, DIM);
        }
        p.button(198, x, 114, v.empty() ? "off" : "verde", "EQUIPAR", -1,
                v.empty() ? null : p.click(player -> p.actions.applyPreset(player, p.state, v.slot())), null);
        p.button(216, x, 114, "escuro", "GUARDAR ATUAL", -1,
                p.click(player -> p.actions.savePreset(player, p.state, v.slot())), p.tip("Guarda o que tens equipado neste preset"));
    }
}
