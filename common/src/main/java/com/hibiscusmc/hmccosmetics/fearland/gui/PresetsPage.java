package com.hibiscusmc.hmccosmetics.fearland.gui;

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
    static final int CARD_Y0 = 63;
    static final int CARD_STEP = 36;
    static final int RIGHT_X = 283;

    private PresetsPage() {}

    static void draw(Painter p) {
        Sheet s = p.sheet;
        List<PresetView> presets = p.snap.presets();
        int shown = Math.min(4, presets.size());
        int sel = shown == 0 ? -1 : Math.min(Math.max(p.state.presetSlot(), 0), shown - 1);
        PresetView current = sel < 0 ? null : presets.get(sel);

        s.base(RIGHT_X, "pre_dir");
        s.base(RIGHT_X + 36, "amo_pre");

        int unlocked = 0;
        for (PresetView v : presets) if (v.unlocked()) unlocked++;
        p.text(49, 11, "OS TEUS PRESETS", DIM);
        s.rightAt(49, 200, 275, unlocked + " / 4", GOLD);

        for (int i = 0; i < shown; i++) card(p, presets.get(i), i, i == sel);
        if (shown == 0) s.centerAt(120, CARD_X + 4, CARD_X + 268, "Os presets não estão disponíveis.", DIM);

        detail(p, current);
    }

    private static void card(Painter p, PresetView v, int i, boolean selected) {
        Sheet s = p.sheet;
        int y = CARD_Y0 + i * CARD_STEP;
        s.plateAt(y, CARD_X, "pre_" + (selected ? "s" : "n") + "_" + (v.unlocked() ? "livre" : "bloq"));
        p.text(y + 7, CARD_X + 34, TextWidth.fit(v.name(), 200, true), v.unlocked() ? TEXT_B : TEXT2);
        if (!v.unlocked()) {
            p.text(y + 19, CARD_X + 34, "Desbloqueia por", DIM);
            p.price(y + 19, CARD_X + 34 + TextWidth.of("Desbloqueia por ", false), v.price(), p.snap.balance() >= v.price() ? CASH : RED);
        } else if (v.empty()) {
            p.text(y + 19, CARD_X + 34, "Vazio · guarda o que tens equipado", DIM);
        } else {
            p.text(y + 19, CARD_X + 34, TextWidth.fit(summary(p, v), 200, false), TEXT2);
        }
        s.hit(y, CARD_X, 272, 34, p.go(p.state.withPresetSlot(i)), p.tip(v.name()));
    }

    /** "3 cosméticos: Coroa do Rei, Aura Solar +1". */
    static @NotNull String summary(@NotNull Painter p, @NotNull PresetView v) {
        List<String> names = new ArrayList<>();
        for (String id : v.cosmetics()) {
            CatalogEntry e = p.snap.known().get(id);
            names.add(e == null ? id : e.name());
        }
        int n = names.size();
        String head = n + (n == 1 ? " cosmético: " : " cosméticos: ");
        return head + String.join(", ", names.subList(0, Math.min(2, n))) + (n > 2 ? " +" + (n - 2) : "");
    }

    private static void detail(Painter p, PresetView v) {
        Sheet s = p.sheet;
        int x = RIGHT_X + 8;
        String first = v == null || v.cosmetics().isEmpty() ? "" : v.cosmetics().get(0);
        s.sampleAt(72, RIGHT_X + 37, p.samples, p.samples.miniId(first));
        if (v == null) return;
        p.text(121, x, TextWidth.fit(v.name(), 114, true), TEXT_B);
        if (!v.unlocked()) {
            p.text(131, x, "Bloqueado", DIM);
            // The price has its own line, as in the shop: with it the label would not fit in the button.
            int w = s.textAt(141, x, "Preço ", TEXT2);
            p.price(141, x + w, v.price(), p.snap.balance() >= v.price() ? CASH : RED);
            p.button(153, x, 114, p.snap.balance() >= v.price() ? "azul" : "off", "DESBLOQUEAR", -1,
                    p.click(player -> p.actions.unlockPreset(player, p.state, v.slot())), null);
            return;
        }
        int n = v.cosmetics().size();
        p.text(131, x, v.empty() ? "Preset vazio" : n + (n == 1 ? " cosmético" : " cosméticos"), TEXT2);
        p.button(153, x, 114, v.empty() ? "off" : "azul", "EQUIPAR", -1,
                v.empty() ? null : p.click(player -> p.actions.applyPreset(player, p.state, v.slot())), null);
        p.button(171, x, 114, "borda", "GUARDAR ATUAL", -1,
                p.click(player -> p.actions.savePreset(player, p.state, v.slot())), p.tip("Guarda o que tens equipado neste preset"));
    }
}
