package com.hibiscusmc.hmccosmetics.fearland.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** What a page draws with: the sheet, the art, the data, and the factories of clicks and common widgets. */
final class Painter {

    static final TextColor C_TEXT = TextColor.color(0xF2F5FA);
    static final TextColor C_TEXT2 = TextColor.color(0xAFC3DA);
    static final TextColor C_DIM = TextColor.color(0x7F93AE);
    static final TextColor C_GOLD = TextColor.color(0xE7B858);
    static final TextColor C_GREEN = TextColor.color(0x6ED08C);
    static final TextColor C_RED = TextColor.color(0xFF7A7A);
    static final TextColor C_BLUE = TextColor.color(0x74B9FA);

    static final Sheet.Style TEXT = Sheet.Style.of(C_TEXT, true);
    static final Sheet.Style TEXT_B = TEXT.asBold();
    static final Sheet.Style TEXT2 = Sheet.Style.of(C_TEXT2, true);
    static final Sheet.Style DIM = Sheet.Style.of(C_DIM, true);
    static final Sheet.Style GOLD = Sheet.Style.of(C_GOLD, true);
    static final Sheet.Style GOLD_B = GOLD.asBold();
    static final Sheet.Style GREEN = Sheet.Style.of(C_GREEN, true);
    static final Sheet.Style RED = Sheet.Style.of(C_RED, true);
    static final Sheet.Style BLUE = Sheet.Style.of(C_BLUE, true);

    // A click works once and for a while: every redraw gives new ones.
    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder()
            .uses(1)
            .lifetime(Duration.ofMinutes(10))
            .build();

    static final int COIN_W = 7;

    final Sheet sheet;
    final SampleArt samples;
    final Tips tips;
    final Actions actions;
    final Snapshot snap;
    final GuiState state;
    private final UUID owner;

    Painter(@NotNull Sheet sheet, @NotNull SampleArt samples, @NotNull Tips tips, @NotNull Actions actions,
            @NotNull Snapshot snap, @NotNull GuiState state, @NotNull UUID owner) {
        this.sheet = sheet;
        this.samples = samples;
        this.tips = tips;
        this.actions = actions;
        this.snap = snap;
        this.state = state;
        this.owner = owner;
    }

    /** A click for the page's owner only; the callback keeps the UUID, never the Player. */
    @NotNull ClickEvent<?> click(@NotNull Consumer<Player> run) {
        UUID who = owner;
        return ClickEvent.callback(audience -> {
            if (audience instanceof Player player && player.getUniqueId().equals(who)) run.accept(player);
        }, ONCE);
    }

    /** A click that draws {@code next}. */
    @NotNull ClickEvent<?> go(@NotNull GuiState next) {
        return click(player -> actions.open(player, next));
    }

    @NotNull HoverEvent<?> tip(@NotNull String text) {
        return tips.text(text);
    }

    void text(int y, int x, @NotNull String text, @NotNull Sheet.Style style) {
        sheet.textAt(y, x, text, style);
    }

    /** The coin beside text whose top is at {@code y}. */
    void coin(int y, int x) {
        sheet.artAt(y, x, "moeda_" + (y % 9));
    }

    /** A price: the coin and the number, left edge at {@code x}. Returns its width. */
    int price(int y, int x, long amount, @NotNull Sheet.Style style) {
        String n = Format.number(amount);
        coin(y, x);
        text(y, x + COIN_W + 3, n, style);
        return COIN_W + 3 + TextWidth.visible(n, style.bold());
    }

    /** The width {@link #price} takes. */
    static int priceWidth(long amount, boolean bold) {
        return COIN_W + 3 + TextWidth.visible(Format.number(amount), bold);
    }

    /**
     * A button {@code w} px wide (130 or 114) with its top at {@code y} (a multiple of 9). {@code style} is
     * azul, borda or off; {@code price} below 0 shows no coin. {@code click} may be null (a button that cannot be
     * pressed).
     */
    void button(int y, int x, int w, @NotNull String style, @NotNull String label, long price,
                @Nullable ClickEvent<?> click, @Nullable HoverEvent<?> hover) {
        sheet.plateAt(y, x, "bt_" + style + "_" + w);
        Sheet.Style look = switch (style) {
            case "azul" -> TEXT_B;
            case "borda" -> TEXT_B;
            default -> Sheet.Style.of(C_DIM, false).asBold();
        };
        int labelW = TextWidth.visible(label, true);
        int total = labelW + (price >= 0 ? 4 + priceWidth(price, false) : 0);
        int at = x + (w - total) / 2;
        int ty = y + 4;
        text(ty, at, label, look);
        if (price >= 0) price(ty, at + labelW + 4, price, style.equals("off") ? DIM : GOLD);
        if (click != null) sheet.hit(y, x, w, 15, click, hover);
    }

    // ---- flattened chat samples

    record Seg(@NotNull String text, @NotNull TextColor color, boolean bold) {}

    static @NotNull List<Seg> flatten(@NotNull Component component) {
        List<Seg> out = new ArrayList<>();
        walk(component, C_TEXT, false, out);
        return out;
    }

    private static void walk(Component c, TextColor color, boolean bold, List<Seg> out) {
        TextColor own = c.color() != null ? c.color() : color;
        TextDecoration.State b = c.decoration(TextDecoration.BOLD);
        boolean isBold = b == TextDecoration.State.NOT_SET ? bold : b == TextDecoration.State.TRUE;
        if (c instanceof TextComponent t && !t.content().isEmpty()) out.add(new Seg(t.content(), own, isBold));
        for (Component child : c.children()) walk(child, own, isBold, out);
    }

    /** The total advance of segments. */
    static int width(@NotNull List<Seg> segs) {
        int total = 0;
        for (Seg s : segs) total += TextWidth.of(s.text(), s.bold());
        return total;
    }

    /** Segments in a row from {@code x}, cut at {@code max} px. */
    void flow(int y, int x, int max, @NotNull List<Seg> segs) {
        int used = 0;
        for (Seg s : segs) {
            int room = max - used;
            if (room <= 0) return;
            String fit = TextWidth.fit(s.text(), room, s.bold());
            Sheet.Style style = Sheet.Style.of(s.color() == null ? NamedTextColor.WHITE : s.color(), true);
            text(y, x + used, fit, s.bold() ? style.asBold() : style);
            used += TextWidth.of(fit, s.bold());
            if (!fit.equals(s.text())) return;
        }
    }
}
