package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.PlayerSkins;
import br.fearland.paper.dialog.Sheet;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Draws a head component as the client does, from the pack's real font and texture (bitmap glyph: scale = height / cell
 * height, advance = width up to the last opaque column + 1, top = 7 - ascent below the line's top): the pixels must be
 * the projection, at the place asked, and the cursor must end where the line's layout expects it.
 */
class HeadFontTest {

    private record Glyph(BufferedImage image, int x, int width, int height, int advance, int ascent) {}

    private static Map<Integer, Glyph> glyphs = new HashMap<>();
    private static final Map<Integer, Integer> spaces = new HashMap<>();

    private static void load(Path fonts) throws IOException {
        JsonObject root = JsonParser.parseString(Files.readString(fonts.resolve("cosmetics_head.json"))).getAsJsonObject();
        BufferedImage image = ImageIO.read(fonts.resolveSibling("textures").resolve("font/cosmetics_head.png").toFile());
        for (JsonElement e : root.getAsJsonArray("providers")) {
            JsonObject p = e.getAsJsonObject();
            if (p.get("type").getAsString().equals("space")) {
                p.getAsJsonObject("advances").entrySet().forEach(s -> spaces.put(s.getKey().codePointAt(0), s.getValue().getAsInt()));
                continue;
            }
            assertEquals("fearland:font/cosmetics_head.png", p.get("file").getAsString());
            int height = p.get("height").getAsInt();
            int ascent = p.get("ascent").getAsInt();
            assertTrue(ascent <= height, "the client refuses an ascent above the height");
            int[] chars = p.getAsJsonArray("chars").get(0).getAsString().codePoints().toArray();
            int cell = image.getWidth() / chars.length;
            assertEquals(image.getHeight(), height, "scale 1");
            for (int i = 0; i < chars.length; i++) {
                int used = 0;
                for (int x = 0; x < cell; x++) {
                    for (int y = 0; y < image.getHeight(); y++) if ((image.getRGB(i * cell + x, y) >>> 24) != 0) used = x + 1;
                }
                glyphs.put(chars[i], new Glyph(image, i * cell, used, height, used + 1, ascent));
            }
        }
    }

    /** Draws {@code c} on {@code out} with the cursor at (x, line top); returns where the cursor ends. */
    private static int draw(Component c, TextColor color, int[] out, int w, int x, int top) {
        TextColor own = c.color() != null ? c.color() : color;
        for (int code : ((TextComponent) c).content().codePoints().toArray()) {
            if (spaces.containsKey(code)) {
                x += spaces.get(code);
                continue;
            }
            Glyph g = glyphs.get(code);
            assertTrue(g != null, "no glyph U+" + Integer.toHexString(code) + " in the pack");
            for (int gy = 0; gy < g.height(); gy++) {
                for (int gx = 0; gx < g.width(); gx++) {
                    if ((g.image().getRGB(g.x() + gx, gy) >>> 24) != 0) out[(top + 7 - g.ascent() + gy) * w + x + gx] = own.value();
                }
            }
            x += g.advance();
        }
        for (Component child : c.children()) x = draw(child, own, out, w, x, top);
        return x;
    }

    @Test
    void theClientDrawsExactlyTheProjectionFromThePacksFont() throws IOException {
        Path fonts = NexoContractTest.fonts();
        assumeTrue(fonts != null && Files.exists(fonts.resolve("cosmetics_head.json")), "the pack with cosmetics_head is not here");
        load(fonts);
        assertEquals(HeadFont.ROWS * HeadFont.WIDTHS.length, glyphs.size());
        Random random = new Random(3);
        int[] argb = new int[64 * 64];
        for (int i = 0; i < argb.length; i++) argb[i] = 0xFF000000 | random.nextInt(0x1000000);
        PlayerSkins.Skin skin = new PlayerSkins.Skin(argb, 64, false);
        for (boolean big : new boolean[]{true, false}) {
            int a = big ? 27 : 8;
            int cols = HeadProjection.width(a), rows = HeadProjection.height(a);
            int[] want = HeadProjection.project(skin, a, big);
            for (int dy = 0; dy <= 8; dy++) {
                int w = 100, h = 90;
                int[] out = new int[w * h];
                Arrays.fill(out, -1);
                int line = 0;
                for (Component slice : Heads.lines(skin, big, 0, dy)) {
                    int end = draw(slice, TextColor.color(0xFFFFFF), out, w, 10, 9 * line++);
                    assertEquals(10 + Sheet.HEAD_ADVANCE, end, "the line's layout");
                }
                int[] got = new int[cols * rows];
                for (int row = 0; row < rows; row++) System.arraycopy(out, (dy + row) * w + 10, got, row * cols, cols);
                assertArrayEquals(want, got, "big=" + big + " dy=" + dy);
                assertEquals(Arrays.stream(want).filter(p -> p != -1).count(), Arrays.stream(out).filter(p -> p != -1).count(),
                        "nothing outside the box");
            }
        }
    }
}
