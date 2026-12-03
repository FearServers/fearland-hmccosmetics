package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.fearland.Card;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The pages of /cosmeticos, drawn in the frame of {@link DialogPainter}: the main menu (six cards), the cosmetics of
 * a card, what the player has equipped and the action slots (emotes and emojis). Each lists raised rows over the
 * whole panel; there is no side panel. What may be equipped or used comes from HMCCosmetics through the
 * {@link DialogModel}; the buttons only ask the {@link Handlers}.
 */
final class DialogPages {

    /** What a button does; the controller implements them against HMCCosmetics, tests pass recorders. */
    interface Handlers {
        void equip(@NotNull Player player, @NotNull String id);

        void remove(@NotNull Player player, @NotNull String id);

        void use(@NotNull Player player, @NotNull String id);

        /** Shows the cosmetic in front of the player for a moment, whether or not it is unlocked. */
        void preview(@NotNull Player player, @NotNull String id);

        void summon(@NotNull Player player);

        void dismiss(@NotNull Player player);
    }

    private static final Sheet.Style CATEGORY_TITLE = DialogPainter.DARK.asBold();
    private static final Sheet.Style CATEGORY_OFF = DialogPainter.SOFT.asBold();
    private static final int BUTTON_GAP = 4;

    private DialogPages() {}

    static @NotNull Sheet render(@NotNull DialogPainter p, @NotNull DialogModel model, @NotNull Handlers handlers) {
        DialogView view = p.view;
        return switch (view.tab()) {
            case CATEGORIES -> view.card() == null ? menu(p, model) : card(p, model, view.card(), handlers);
            case EQUIPPED -> equipped(p, model, handlers);
            case ACTIONS -> actions(p, model, handlers);
        };
    }

    // ---- the main menu: six cards, two rows of three

    static @NotNull Sheet menu(@NotNull DialogPainter p, @NotNull DialogModel model) {
        Sheet s = p.frame(DialogPainter.MENU_ROWS);
        p.heading(s, p.config.text("menu-title"));
        List<DialogModel.CardView> cards = model.cards();
        for (int i = 0; i < cards.size(); i++) {
            DialogModel.CardView c = cards.get(i);
            Card card = c.card();
            String title = p.config.title(card);
            Component tip = DialogPainter.hover(c.available() ? p.config.text("open-hover", "category", title)
                    : p.config.text("unavailable-hover"));
            String description = c.available() ? p.config.description(card) : p.config.text("unavailable");
            ClickEvent<?> click = c.available() ? p.click(pl -> p.navigation.open(pl, DialogView.of(card))) : null;
            p.card(s, i, title, description, card.icon(), c.available(), click, tip);
        }
        return s;
    }

    // ---- the cosmetics of one card: a row each, with its state and its buttons

    static @NotNull Sheet card(@NotNull DialogPainter p, @NotNull DialogModel model, @NotNull Card card,
                               @NotNull Handlers handlers) {
        List<DialogModel.CosmeticView> all = model.in(card);
        Paging paging = Paging.of(all.size(), p.view.page());
        Sheet s = p.frame(paging.rows());
        p.heading(s, p.config.title(card));
        header(p, s, paging, p.click(pl -> p.navigation.open(pl, DialogView.menu())));
        boolean types = card.categories().stream().mapToInt(c -> c.slots().size()).sum() > 1;
        listRows(p, s, paging.slice(all), model, handlers, false, types, p.config.text("empty-category"));
        return s;
    }

    /** The back button and, when the list has several pages, the pager to its left. */
    private static void header(DialogPainter p, Sheet s, Paging paging, @Nullable ClickEvent<?> back) {
        int end = back != null ? p.back(s, back) : DialogPainter.rowEnd();
        if (paging.pages() > 1) p.pager(s, end, paging.at(), paging.pages());
    }

    // ---- what the player has equipped, to remove it

    static @NotNull Sheet equipped(@NotNull DialogPainter p, @NotNull DialogModel model, @NotNull Handlers handlers) {
        List<DialogModel.CosmeticView> all = model.equipped();
        Paging paging = Paging.of(all.size(), p.view.page());
        Sheet s = p.frame(paging.rows());
        p.heading(s, p.config.text("equipped-title"));
        header(p, s, paging, null);
        listRows(p, s, paging.slice(all), model, handlers, true, true, p.config.text("empty-equipped"));
        return s;
    }

    // ---- the action slots: emotes and emojis, used on the spot

    static @NotNull Sheet actions(@NotNull DialogPainter p, @NotNull DialogModel model, @NotNull Handlers handlers) {
        List<DialogModel.CosmeticView> all = model.usable();
        Paging paging = Paging.of(all.size(), p.view.page());
        Sheet s = p.frame(paging.rows());
        p.heading(s, p.config.text("actions-title"));
        header(p, s, paging, null);
        listRows(p, s, paging.slice(all), model, handlers, false, true, p.config.text("empty-actions"));
        return s;
    }

    // ---- rows of cosmetics

    /**
     * {@code removeOnly}: the list of what is equipped, where the only action is to remove. {@code types}: the sub-type
     * of each cosmetic ("Chapéu") leads its line.
     */
    private static void listRows(DialogPainter p, Sheet s, List<DialogModel.CosmeticView> shown, DialogModel model,
                                 Handlers handlers, boolean removeOnly, boolean types, String emptyText) {
        if (shown.isEmpty()) {
            p.empty(s, DialogPainter.base(0), emptyText);
            return;
        }
        for (int i = 0; i < shown.size(); i++) {
            DialogModel.CosmeticView c = shown.get(i);
            List<Action> actions = actions(p, c, model, handlers, removeOnly);
            int base = DialogPainter.base(i);
            // From the right edge: the main action (last in the list) first, the others to its left.
            int x = DialogPainter.rowEnd();
            int[] xs = new int[actions.size()];
            int[] ws = new int[actions.size()];
            for (int a = actions.size() - 1; a >= 0; a--) {
                ws[a] = p.buttonWidth(actions.get(a).icon(), actions.get(a).label());
                x -= ws[a];
                xs[a] = x;
                x -= BUTTON_GAP;
            }
            int textEnd = xs[0];
            boolean off = !c.unlocked() || !c.available();
            p.row(s, base, new DialogPainter.RowSpec("cat_" + c.category().id() + (off && !removeOnly ? "_off" : ""),
                    c.name(), off && !removeOnly ? CATEGORY_OFF : CATEGORY_TITLE, subOf(p, c, types, removeOnly),
                    c.unlocked() || removeOnly ? DialogPainter.DARK : DialogPainter.SOFT, tooltip(p, c),
                    c.equipped() && c.kind() != DialogModel.Kind.USE), textEnd);
            for (int a = 0; a < actions.size(); a++) {
                Action action = actions.get(a);
                p.button(s, base, xs[a], ws[a], action.style(), action.icon(), action.label(), action.click(), action.tip());
            }
        }
    }

    private static String subOf(DialogPainter p, DialogModel.CosmeticView c, boolean types, boolean removeOnly) {
        String type = p.config.slotLabel(c.slot());
        String text;
        if (removeOnly) {
            text = "";
        } else if (!c.available()) {
            text = p.config.text("unavailable");
        } else if (!c.unlocked()) {
            text = c.requirement() != null ? c.requirement() : p.config.text("locked");
        } else {
            text = c.description();
        }
        if (!types) return text.isEmpty() ? p.config.title(c.category()) : text;
        return text.isEmpty() ? type : type + " \u00b7 " + text;
    }

    private static Component tooltip(DialogPainter p, DialogModel.CosmeticView c) {
        Component out = Component.text(c.name(), NamedTextColor.WHITE);
        if (!c.description().isEmpty()) {
            out = out.appendNewline().append(Component.text(c.description(), TextColor.color(0xD0D0D0)));
        }
        if (!c.available()) {
            out = out.appendNewline().append(Component.text(p.config.text("unavailable-hover"), NamedTextColor.RED));
        } else if (!c.unlocked()) {
            out = out.appendNewline().append(Component.text(c.requirement() != null ? c.requirement()
                    : p.config.text("locked-hover"), NamedTextColor.YELLOW));
        }
        return out;
    }

    /** A button of a row: plate, label, optional icon, tooltip and the click (null when it cannot be pressed). */
    private record Action(@NotNull String label, @Nullable String icon, @NotNull String style,
                          @Nullable ClickEvent<?> click, @NotNull Component tip) {}

    private static final String GREEN = "r_bt_verde";
    private static final String DARK = "r_bt_escuro";

    /**
     * The buttons of a row, left to right: the preview (a demonstration, so also for what is locked) and the main
     * action at the right edge. A cosmetic its category switched off on this server has no buttons but the dead one.
     */
    private static List<Action> actions(DialogPainter p, DialogModel.CosmeticView c, DialogModel model, Handlers handlers,
                                        boolean removeOnly) {
        String id = c.id();
        String name = c.name();
        Action main = mainAction(p, c, model, handlers, removeOnly);
        if (!c.available()) return List.of(main);
        Action preview = new Action(p.config.text("preview"), null, DARK, p.click(pl -> handlers.preview(pl, id)),
                DialogPainter.hover(p.config.text("preview-hover", "name", name)));
        return List.of(preview, main);
    }

    private static Action mainAction(DialogPainter p, DialogModel.CosmeticView c, DialogModel model, Handlers handlers,
                                     boolean removeOnly) {
        String id = c.id();
        String name = c.name();
        if (removeOnly) return removeAction(p, handlers, id, name);
        if (!c.available()) {
            return new Action(p.config.text("unavailable-short"), null, DARK, null,
                    DialogPainter.hover(p.config.text("unavailable-hover")));
        }
        if (!c.unlocked()) {
            return new Action(p.config.text("locked"), null, DARK, null,
                    DialogPainter.hover(c.requirement() != null ? c.requirement() : p.config.text("locked-hover")));
        }
        return switch (c.kind()) {
            case USE -> new Action(p.config.text("use"), "r_ic_play", GREEN, p.click(pl -> handlers.use(pl, id)),
                    DialogPainter.hover(p.config.text("use-hover", "name", name)));
            case MOUNT -> {
                if (!c.equipped()) yield equipAction(p, handlers, id, name);
                if (model.mounted()) {
                    yield new Action(p.config.text("dismount"), null, GREEN, p.click(handlers::dismiss),
                            DialogPainter.hover(p.config.text("dismount-hover", "name", name)));
                }
                yield new Action(p.config.text("mount"), "r_ic_play", GREEN, p.click(handlers::summon),
                        DialogPainter.hover(p.config.text("mount-hover", "name", name)));
            }
            case EQUIP -> c.equipped() ? removeAction(p, handlers, id, name) : equipAction(p, handlers, id, name);
        };
    }

    private static Action removeAction(DialogPainter p, Handlers handlers, String id, String name) {
        return new Action(p.config.text("remove"), null, GREEN, p.click(pl -> handlers.remove(pl, id)),
                DialogPainter.hover(p.config.text("remove-hover", "name", name)));
    }

    private static Action equipAction(DialogPainter p, Handlers handlers, String id, String name) {
        return new Action(p.config.text("equip"), "r_ic_play", GREEN, p.click(pl -> handlers.equip(pl, id)),
                DialogPainter.hover(p.config.text("equip-hover", "name", name)));
    }

    /** Pages of {@link DialogPainter#PER_PAGE} rows; a paged list always has the tallest frame. */
    record Paging(int at, int pages, int count) {

        static Paging of(int total, int page) {
            int pages = Math.max(1, (total + DialogPainter.PER_PAGE - 1) / DialogPainter.PER_PAGE);
            int at = Math.min(Math.max(0, page), pages - 1);
            int count = Math.min(DialogPainter.PER_PAGE, total - at * DialogPainter.PER_PAGE);
            return new Paging(at, pages, Math.max(0, count));
        }

        int rows() {
            return pages > 1 ? 3 : DialogPainter.frameRows(count);
        }

        <T> List<T> slice(List<T> all) {
            int from = at * DialogPainter.PER_PAGE;
            return all.subList(from, from + count);
        }
    }
}
