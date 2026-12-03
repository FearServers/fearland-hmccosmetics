package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.fearland.Category;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The pages of /cosmeticos, drawn in the frame of {@link DialogPainter}: the list of categories, the cosmetics of
 * a category, what the player has equipped and the action slots (emotes and emojis). Each is a heading and a list
 * of raised rows on the left panel and the information panel on the right. What may be equipped or used comes from
 * HMCCosmetics through the {@link DialogModel}; the buttons only ask the {@link Handlers}.
 */
final class DialogPages {

    /** What a button does; the controller implements them against HMCCosmetics, tests pass recorders. */
    interface Handlers {
        void equip(@NotNull Player player, @NotNull String id);

        void remove(@NotNull Player player, @NotNull String id);

        void use(@NotNull Player player, @NotNull String id);

        void summon(@NotNull Player player);

        void dismiss(@NotNull Player player);
    }

    private static final Sheet.Style CATEGORY_TITLE = DialogPainter.DARK.asBold();
    private static final Sheet.Style CATEGORY_OFF = DialogPainter.SOFT.asBold();

    private DialogPages() {}

    static @NotNull Sheet render(@NotNull DialogPainter p, @NotNull DialogModel model, @NotNull Handlers handlers) {
        DialogView view = p.view;
        return switch (view.tab()) {
            case CATEGORIES -> view.category() == null ? categories(p, model) : category(p, model, view.category(), handlers);
            case EQUIPPED -> equipped(p, model, handlers);
            case ACTIONS -> actions(p, model, handlers);
        };
    }

    // ---- the list of categories: one row per category, its count, a button to open it

    static @NotNull Sheet categories(@NotNull DialogPainter p, @NotNull DialogModel model) {
        List<DialogModel.CategoryView> all = model.categories();
        Paging paging = Paging.of(all.size(), p.view.page());
        Sheet s = p.frame(paging.rows());
        s.text(5, 14, 1, p.config.text("categories-title"), DialogPainter.HEADING);
        if (paging.pages() > 1) p.pager(s, paging.at(), paging.pages());

        String label = p.config.text("open");
        String icon = "r_ic_play";
        int w = p.buttonWidth(icon, label);
        int x = DialogPainter.rowEnd() - w;
        List<DialogModel.CategoryView> shown = paging.slice(all);
        for (int i = 0; i < shown.size(); i++) {
            DialogModel.CategoryView c = shown.get(i);
            Category category = c.category();
            String title = p.config.title(category);
            int base = DialogPainter.base(i);
            Component tip = DialogPainter.hover(c.available() ? p.config.text("open-hover", "category", title)
                    : p.config.text("unavailable-hover"));
            String sub = c.available() ? p.config.text("unlocked-count", "unlocked", String.valueOf(c.unlocked()),
                    "total", String.valueOf(c.total())) : p.config.text("unavailable");
            p.row(s, base, new DialogPainter.RowSpec("cat_" + category.id() + (c.available() ? "" : "_off"), title,
                    c.available() ? CATEGORY_TITLE : CATEGORY_OFF, sub, DialogPainter.DARK, tip, false), x);
            ClickEvent<?> click = c.available() ? p.click(pl -> p.navigation.open(pl, DialogView.of(category))) : null;
            p.button(s, base, x, w, "r_bt_verde", icon, label, click, tip);
        }

        int unlocked = 0, total = 0, equipped = 0, off = 0;
        for (DialogModel.CategoryView c : all) {
            unlocked += c.unlocked();
            total += c.total();
            equipped += c.equipped();
            if (!c.available()) off++;
        }
        StringBuilder info = new StringBuilder(p.config.text("info-categories", "unlocked", String.valueOf(unlocked),
                "total", String.valueOf(total), "equipped", String.valueOf(equipped)));
        if (off > 0) info.append('\n').append(p.config.text("info-unavailable", "count", String.valueOf(off)));
        p.info(s, paging.rows(), p.config.text("info-title"), info.toString(), null);
        return s;
    }

    // ---- the cosmetics of one category: a row each, with its state and its button

    static @NotNull Sheet category(@NotNull DialogPainter p, @NotNull DialogModel model, @NotNull Category category,
                                   @NotNull Handlers handlers) {
        DialogModel.CategoryView counts = model.category(category);
        String title = p.config.title(category);
        List<DialogModel.CosmeticView> all = model.in(category);
        Paging paging = Paging.of(all.size(), p.view.page());
        Sheet s = p.frame(paging.rows());
        s.text(5, 14, 1, title, DialogPainter.HEADING);
        if (paging.pages() > 1) p.pager(s, paging.at(), paging.pages());
        listRows(p, s, paging.slice(all), model, handlers, false, p.config.text("empty-category"));

        StringBuilder info = new StringBuilder(p.config.description(category));
        String hint = p.config.hint(category);
        if (hint != null) info.append('\n').append(hint);
        info.append('\n').append(p.config.text("info-category-counts", "unlocked", String.valueOf(counts.unlocked()),
                "total", String.valueOf(counts.total())));
        String worn = model.equippedIn(category);
        if (counts.available()) {
            info.append('\n').append(worn.isEmpty() ? p.config.text("info-equipped-none")
                    : p.config.text("info-equipped-now", "name", worn));
        } else {
            info.append('\n').append(p.config.text("info-category-off"));
        }
        p.info(s, paging.rows(), p.config.text("info-title"), info.toString(),
                p.click(pl -> p.navigation.open(pl, DialogView.categories())));
        return s;
    }

    // ---- what the player has equipped, to remove it

    static @NotNull Sheet equipped(@NotNull DialogPainter p, @NotNull DialogModel model, @NotNull Handlers handlers) {
        List<DialogModel.CosmeticView> all = model.equipped();
        Paging paging = Paging.of(all.size(), p.view.page());
        Sheet s = p.frame(paging.rows());
        s.text(5, 14, 1, p.config.text("equipped-title"), DialogPainter.HEADING);
        if (paging.pages() > 1) p.pager(s, paging.at(), paging.pages());
        listRows(p, s, paging.slice(all), model, handlers, true, p.config.text("empty-equipped"));
        p.info(s, paging.rows(), p.config.text("info-title"),
                p.config.text("info-equipped", "count", String.valueOf(all.size())), null);
        return s;
    }

    // ---- the action slots: emotes and emojis, used on the spot

    static @NotNull Sheet actions(@NotNull DialogPainter p, @NotNull DialogModel model, @NotNull Handlers handlers) {
        List<DialogModel.CosmeticView> all = model.usable();
        Paging paging = Paging.of(all.size(), p.view.page());
        Sheet s = p.frame(paging.rows());
        s.text(5, 14, 1, p.config.text("actions-title"), DialogPainter.HEADING);
        if (paging.pages() > 1) p.pager(s, paging.at(), paging.pages());
        listRows(p, s, paging.slice(all), model, handlers, false, p.config.text("empty-actions"));
        p.info(s, paging.rows(), p.config.text("info-title"), p.config.text("info-actions"), null);
        return s;
    }

    // ---- rows of cosmetics

    /** {@code removeOnly}: the list of what is equipped, where the only action is to remove. */
    private static void listRows(DialogPainter p, Sheet s, List<DialogModel.CosmeticView> shown, DialogModel model,
                                 Handlers handlers, boolean removeOnly, String emptyText) {
        if (shown.isEmpty()) {
            p.empty(s, DialogPainter.base(0), emptyText);
            return;
        }
        for (int i = 0; i < shown.size(); i++) {
            DialogModel.CosmeticView c = shown.get(i);
            Action action = action(p, c, model, handlers, removeOnly);
            int w = p.buttonWidth(action.icon(), action.label());
            int x = DialogPainter.rowEnd() - w;
            int base = DialogPainter.base(i);
            boolean off = !c.unlocked() || !c.available();
            String sub = removeOnly ? p.config.title(c.category()) : subOf(p, c);
            p.row(s, base, new DialogPainter.RowSpec("cat_" + c.category().id() + (off && !removeOnly ? "_off" : ""),
                    c.name(), off && !removeOnly ? CATEGORY_OFF : CATEGORY_TITLE, sub,
                    c.unlocked() || removeOnly ? DialogPainter.DARK : DialogPainter.SOFT, tooltip(p, c),
                    c.equipped() && c.kind() != DialogModel.Kind.USE), x);
            p.button(s, base, x, w, "r_bt_verde", action.icon(), action.label(), action.click(), action.tip());
        }
    }

    private static String subOf(DialogPainter p, DialogModel.CosmeticView c) {
        if (!c.available()) return p.config.text("unavailable");
        if (!c.unlocked()) return c.requirement() != null ? c.requirement() : p.config.text("locked");
        return c.description().isEmpty() ? p.config.title(c.category()) : c.description();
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

    /** The button of a row: label, optional icon, tooltip and the click (null when it cannot be pressed). */
    private record Action(@NotNull String label, @Nullable String icon, @Nullable ClickEvent<?> click,
                          @NotNull Component tip) {}

    private static Action action(DialogPainter p, DialogModel.CosmeticView c, DialogModel model, Handlers handlers,
                                 boolean removeOnly) {
        String id = c.id();
        String name = c.name();
        if (removeOnly) {
            return new Action(p.config.text("remove"), null, p.click(pl -> handlers.remove(pl, id)),
                    DialogPainter.hover(p.config.text("remove-hover", "name", name)));
        }
        if (!c.available()) {
            return new Action(p.config.text("unavailable-short"), null, null,
                    DialogPainter.hover(p.config.text("unavailable-hover")));
        }
        if (!c.unlocked()) {
            return new Action(p.config.text("locked"), null, null,
                    DialogPainter.hover(c.requirement() != null ? c.requirement() : p.config.text("locked-hover")));
        }
        return switch (c.kind()) {
            case USE -> new Action(p.config.text("use"), "r_ic_play", p.click(pl -> handlers.use(pl, id)),
                    DialogPainter.hover(p.config.text("use-hover", "name", name)));
            case MOUNT -> {
                if (!c.equipped()) yield equipAction(p, handlers, id, name);
                if (model.mounted()) {
                    yield new Action(p.config.text("dismount"), null, p.click(handlers::dismiss),
                            DialogPainter.hover(p.config.text("dismount-hover", "name", name)));
                }
                yield new Action(p.config.text("mount"), "r_ic_play", p.click(handlers::summon),
                        DialogPainter.hover(p.config.text("mount-hover", "name", name)));
            }
            case EQUIP -> c.equipped()
                    ? new Action(p.config.text("remove"), null, p.click(pl -> handlers.remove(pl, id)),
                            DialogPainter.hover(p.config.text("remove-hover", "name", name)))
                    : equipAction(p, handlers, id, name);
        };
    }

    private static Action equipAction(DialogPainter p, Handlers handlers, String id, String name) {
        return new Action(p.config.text("equip"), "r_ic_play", p.click(pl -> handlers.equip(pl, id)),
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
