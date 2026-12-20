package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogArt;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/**
 * The art of the /cosmeticos dialog: the charmaps the testkit generates ({@code testkit/textures}, kit
 * {@code cosmetics}) bundled in the jar, read by the API's {@link DialogArt}.
 */
final class GuiArt {

    private GuiArt() {}

    /** The pieces of the font {@code fearland:cosmetics_gui}. */
    static @NotNull DialogArt bundled() {
        try (Reader reader = resource("/fearland/cosmetics-gui-charmap.json")) {
            return DialogArt.load(reader);
        } catch (IOException e) {
            throw new IllegalStateException("could not read the cosmetics charmap", e);
        }
    }

    private static DialogArt ultraTags;

    /** The real Ultra tags as pieces ({@code fearland:cosmetics_ultra}; fearland-server {@code nexo/source/cosmeticos_ultra}). */
    static synchronized @NotNull DialogArt ultraTags() {
        if (ultraTags == null) {
            try (Reader reader = resource("/fearland/cosmetics-ultra-charmap.json")) {
                ultraTags = DialogArt.loadPieces(reader);
            } catch (IOException e) {
                throw new IllegalStateException("could not read the Ultra tags charmap", e);
            }
        }
        return ultraTags;
    }

    static Reader resource(String path) {
        InputStream in = Objects.requireNonNull(GuiArt.class.getResourceAsStream(path), path + " missing from the jar");
        return new InputStreamReader(in, StandardCharsets.UTF_8);
    }
}
