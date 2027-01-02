package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogScreen;

import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The menu for Bedrock players: native dialogs, which Geyser shows as forms. No pack art and no hover, so it is a plain
 * list: the places and what is owned for each, the four pieces of the shop, and how far each collection is.
 */
final class BedrockList {

    record Option(@NotNull String label, @NotNull Consumer<Player> run) {}

    private BedrockList() {}

    /** Floodgate's ids have the high half at zero (same rule as the clan menu). */
    static boolean is(@NotNull UUID id) {
        return id.getMostSignificantBits() == 0;
    }

    static @NotNull List<String> lines(@NotNull Snapshot snap, @NotNull GuiState state) {
        List<String> out = new ArrayList<>();
        if (state.notice() != null) out.add(state.notice().text());
        Confirm asked = state.confirm();
        if (asked != null) {
            String what = switch (asked.kind()) {
                case BUY -> asked.name();
                case UNLOCK -> Texts.t("gui.acao.desbloquear") + " " + Texts.t("gui.presets.titulo", asked.slot());
                case UPDATE -> Texts.t("gui.acao.atualizar") + " " + Texts.t("gui.presets.titulo", asked.slot());
            };
            out.add(asked.price() > 0 ? what + ", " + Format.number(asked.price()) + " " + snap.symbol() : what);
        }
        if (state.tab() == GuiState.Tab.LOJA) out.add(Texts.t("gui.dica.saldo", Format.number(snap.balance()), snap.symbol()));
        if (state.tab() == GuiState.Tab.COLECAO) {
            snap.collections().forEach((id, name) -> {
                List<Card> pieces = snap.cards().stream().filter(c -> id.equals(c.entry().collection())).toList();
                out.add(Texts.t("gui.album.titulo", name) + ": " + pieces.stream().filter(c -> c.state() != OwnState.LOCKED).count() + "/" + pieces.size());
                for (Card c : pieces) out.add(c.entry().name() + (c.state() == OwnState.LOCKED ? " (" + Texts.t("gui.album.sem") + ")" : ""));
            });
        }
        if (state.tab() == GuiState.Tab.VISUAL && state.equipped()) { // what the Java rows say: hours, on or off
            for (Card c : snap.products()) out.add(c.entry().name() + ": " + VisualPage.secondLine(snap, c));
        }
        return out;
    }

    static @NotNull List<Option> options(@NotNull Actions actions, @NotNull Snapshot snap, @NotNull GuiState state) {
        List<Option> out = new ArrayList<>();
        GuiState home = GuiState.of(GuiState.Tab.VISUAL);
        if (state.confirm() != null) {
            out.add(new Option(Texts.t("gui.acao.confirmar"), p -> actions.confirm(p, state)));
        } else if (state.tab() == GuiState.Tab.LOJA) {
            for (Card c : snap.products()) {
                if (c.state() != OwnState.LOCKED) continue;
                var e = c.entry();
                out.add(new Option(e.name() + ", " + Format.number(e.price()),
                        p -> actions.open(p, state.withConfirm(Confirm.buy(e.id(), e.name(), e.price())))));
            }
        } else if (state.tab() == GuiState.Tab.PRESETS) {
            presets(out, actions, snap, state);
        } else if (state.tab() == GuiState.Tab.VISUAL && (state.place() != null || state.equipped())) {
            for (Card c : state.equipped() ? snap.products() : snap.cards()) {
                if (state.equipped() && snap.capsules().getOrDefault(c.entry().id(), com.hibiscusmc.hmccosmetics.fearland.model.Capsule.NONE).count() > 0) {
                    out.add(new Option(Texts.t("gui.extras.ativar") + ": " + c.entry().name()
                            + " (" + Format.hours(snap.capsules().get(c.entry().id()).each()) + ")", p -> actions.activate(p, state, c.entry().id())));
                }
                if (c.state() == OwnState.LOCKED) continue;
                String id = c.entry().id();
                boolean worn = c.state() == OwnState.EQUIPPED;
                String verb = state.equipped() ? (worn ? "gui.extras.desligar" : "gui.extras.ligar") : (worn ? "gui.visual.tirar" : "gui.visual.ligar");
                out.add(new Option(Texts.t(verb) + ": " + c.entry().name(),
                        p -> {
                            if (worn) actions.unequip(p, state, id);
                            else actions.equip(p, state, id);
                        }));
            }
        } else if (state.tab() == GuiState.Tab.VISUAL) {
            for (Category place : VisualPage.PLACES) {
                out.add(new Option(Texts.t("gui.categoria." + place.id()), p -> actions.open(p, home.withPlace(place))));
            }
            if (snap.hasExtras()) out.add(new Option(Texts.t("gui.visual.extras"), p -> actions.open(p, home.withEquipped(true))));
        }
        if (state.confirm() != null || state.place() != null || state.equipped()) {
            GuiState back = state.place() != null || state.equipped() ? home : state.withConfirm(null);
            out.add(new Option(Texts.t("gui.acao.voltar"), p -> actions.open(p, back)));
        } else {
            for (GuiState.Tab tab : List.of(GuiState.Tab.VISUAL, GuiState.Tab.LOJA, GuiState.Tab.COLECAO)) {
                if (tab != state.tab()) out.add(new Option(tab.title(), p -> actions.open(p, GuiState.of(tab))));
            }
        }
        return out;
    }

    private static void presets(List<Option> out, Actions actions, Snapshot snap, GuiState state) {
        for (var v : snap.presets()) {
            int slot = v.slot();
            String name = Texts.t("gui.presets.titulo", slot);
            if (!v.unlocked()) {
                if (v.price() >= 0) out.add(new Option(Texts.t("gui.acao.desbloquear") + " " + name + ", " + Format.number(v.price()),
                        p -> actions.open(p, state.withConfirm(Confirm.unlock(slot, v.price())))));
            } else if (v.empty()) {
                out.add(new Option(Texts.t("gui.acao.salvar") + " " + name, p -> actions.savePreset(p, state, slot)));
            } else {
                out.add(new Option(Texts.t("gui.acao.equipar") + " " + name, p -> actions.applyPreset(p, state, slot)));
                out.add(new Option(Texts.t("gui.acao.atualizar") + " " + name, p -> actions.open(p, state.withConfirm(Confirm.update(slot)))));
            }
        }
    }

    static void show(@NotNull Player player, @NotNull Actions actions, @NotNull Snapshot snap, @NotNull GuiState state) {
        UUID owner = player.getUniqueId();
        var buttons = options(actions, snap, state).stream()
                .map(o -> DialogScreen.nativeButton(Component.text(o.label()), 250, owner, (clicker, data) -> o.run().accept(clicker)))
                .toList();
        String text = String.join("\n", lines(snap, state));
        var base = DialogBase.builder(Component.text(Texts.t("gui.titulo")))
                .canCloseWithEscape(true)
                .pause(false)
                .afterAction(DialogBase.DialogAfterAction.NONE);
        if (!text.isEmpty()) base.body(List.of(DialogBody.plainMessage(Component.text(text), 300)));
        var built = base.build();
        player.showDialog(Dialog.create(f -> f.empty().base(built).type(DialogType.multiAction(buttons).columns(1).build())));
    }
}
