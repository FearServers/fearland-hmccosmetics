package com.hibiscusmc.hmccosmetics.fearland.spray;

import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/**
 * SPRAY and EMOJI keys: {@code glyph} (the character(s) in the pack font), {@code font} (default
 * {@code fearland:cosmeticos}), {@code scale} (default 1) and {@code height} (blocks the glyph is tall at
 * scale 1, default 1.0; only used to centre the display on its anchor).
 */
public record GlyphSpec(@NotNull String glyph, @NotNull String font, float scale, float height) {

    public static @NotNull GlyphSpec parse(@NotNull FearlandCosmetic cosmetic) {
        String glyph = cosmetic.node("glyph").getString();
        if (glyph == null || glyph.isEmpty()) throw new IllegalArgumentException(cosmetic.getId() + " has no glyph");
        return new GlyphSpec(glyph, cosmetic.node("font").getString("fearland:cosmeticos"),
            (float) cosmetic.node("scale").getDouble(1.0), (float) cosmetic.node("height").getDouble(1.0));
    }

    public @NotNull Component component() {
        return Component.text(glyph).font(Key.key(font));
    }
}
