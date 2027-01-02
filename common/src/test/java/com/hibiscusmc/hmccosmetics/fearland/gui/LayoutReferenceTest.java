package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.core.rarity.Rarity;
import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * CMN-11: a screen has the pieces of its reference, 0 px off, and its click areas at most 4 px off. The reference is
 * {@code layout.json} of the change cosmeticos-menu-v3, copied as it is: it is never edited to pass.
 * shortcut: only the place page (02, 02b, 02c); the other screens join with tasks 7.4 and 7.5.
 */
class LayoutReferenceTest {

    private static final JsonObject LAYOUT = JsonParser.parseReader(new InputStreamReader(
            LayoutReferenceTest.class.getResourceAsStream("/layout.json"), StandardCharsets.UTF_8)).getAsJsonObject();

    @Test
    void hatPlace() {
        // 48 hats; the reference has the Coroa Real seventh, after the divine one and five legendary ones
        check("02-lugar-chapeu", hats(48), Category.CHAPEU, 0);
    }

    @Test
    void hatPlaceLastPage() {
        check("02b-lugar-chapeu-ultima-pagina", hats(45), Category.CHAPEU, 2);
    }

    @Test
    void balloonPlaceWithNothingInUse() {
        FakeCosmetics fake = empty();
        add(fake, Category.BALOES, "satiro", "Balão Sátiro", Rarity.DIVINA, OwnState.OWNED);
        many(fake, Category.BALOES, Rarity.LENDARIA, 4);
        many(fake, Category.BALOES, Rarity.EPICA, 8);
        many(fake, Category.BALOES, Rarity.RARA, 11);
        check("02c-lugar-balao", fake, Category.BALOES, 0);
    }

    private static FakeCosmetics hats(int total) {
        FakeCosmetics fake = empty();
        add(fake, Category.CHAPEU, "divina", "Coroa Divina", Rarity.DIVINA, OwnState.OWNED);
        for (int i = 0; i < 5; i++) add(fake, Category.CHAPEU, "antes" + i, "Asas " + i, Rarity.LENDARIA, OwnState.OWNED);
        add(fake, Category.CHAPEU, "coroa_real", "Coroa Real", Rarity.LENDARIA, OwnState.EQUIPPED);
        add(fake, Category.CHAPEU, "depois", "Elmo", Rarity.LENDARIA, OwnState.OWNED);
        many(fake, Category.CHAPEU, Rarity.EPICA, 8);
        many(fake, Category.CHAPEU, Rarity.COMUM, total - 16);
        return fake;
    }

    private static FakeCosmetics empty() {
        FakeCosmetics fake = new FakeCosmetics(0);
        fake.catalog.values().forEach(List::clear);
        fake.states.clear();
        fake.balance = 5200;
        return fake;
    }

    private static void many(FakeCosmetics fake, Category category, Rarity rarity, int n) {
        for (int i = 0; i < n; i++) {
            add(fake, category, rarity.id() + i, "Peça " + (100 + i), rarity, OwnState.OWNED);
        }
    }

    private static void add(FakeCosmetics fake, Category category, String id, String name, Rarity rarity, OwnState state) {
        fake.catalog.get(category).add(new CatalogEntry(id, category, name, rarity, 0, Origin.GRATIS, ""));
        fake.states.put(id, state);
    }

    // ---- the comparer

    private record Text(String text, int x, int y, String color, boolean shadow) {}

    private static void check(String screen, FakeCosmetics fake, Category place, int page) {
        DialogArt art = GuiArt.bundled();
        GuiState state = GuiState.of(GuiState.Tab.VISUAL).withPlace(place).withPage(page);
        Snapshot snap = Snapshot.collect(fake, null, state, Instant.parse("2026-12-05T12:00:00Z"));
        Sheet sheet = Pages.sheet(art, state);
        Pages.draw(new Painter(sheet, SampleArt.bundled(), Tips.PLAIN, Actions.NONE, snap, state, UUID.randomUUID()));
        assertEquals(List.of(), sheet.problems(), screen);
        pixels(screen, sheet);
        // the big sample is not in layout.json: 2x, centred on 114, its foot under the band (design.md)
        sheet.placed().stream().filter(d -> d.id().startsWith("big_"))
                .forEach(d -> assertEquals("10,27", d.x() + "," + d.y(), screen));

        List<Text> texts = texts(sheet);
        List<Sheet.Placed> left = new ArrayList<>(sheet.placed());
        List<String> wrong = new ArrayList<>();
        String tone = "";
        for (JsonElement element : LAYOUT.getAsJsonObject(screen).getAsJsonArray("pecas")) {
            JsonObject p = element.getAsJsonObject();
            String type = p.get("tipo").getAsString();
            int x = p.has("x") ? p.get("x").getAsInt() : 0;
            int y = p.get("y").getAsInt();
            switch (type) {
                case "botao" -> {
                    int w = p.get("w").getAsInt(), h = p.get("h").getAsInt();
                    tone = p.get("tom").getAsString();
                    String id = "bt_" + tone + "_" + h;
                    take(left, wrong, id + "_e", x, y);
                    take(left, wrong, id + "_d", x + w - 2, y);
                    if (p.has("texto")) {
                        String label = p.get("texto").getAsString();
                        text(texts, wrong, label, x + 4 + (w - 8 - TextWidth.visible(label, false)) / 2, y + (h - 9) / 2, null, true);
                    }
                }
                case "texto" -> {
                    String text = p.get("texto").getAsString();
                    if (p.has("centro")) x = p.get("centro").getAsInt() - TextWidth.visible(text, false) / 2;
                    text(texts, wrong, text, x, y, p.get("cor").getAsString(), p.get("sombra").getAsBoolean());
                }
                case "imagem" -> {
                    String id = p.get("id").getAsString();
                    if (id.startsWith("r_")) id = "v2_etq_" + id.substring(2);
                    // the reference names the arrow; on a grey button it is the grey one
                    if (id.startsWith("ar_") && offAt(screen, x - 8)) id += "_off";
                    take(left, wrong, id, x, y);
                }
                case "painel" -> {
                    take(left, wrong, "v5_painel_" + p.get("w").getAsInt(), x, y);
                }
                case "retangulo" -> {
                    String color = p.get("cor").getAsString();
                    // the balance box and the stage are one drawing each; their inner rectangles are inside it
                    if (color.equals("#000")) {
                        take(left, wrong, "v5_saldo_e", x, y);
                        take(left, wrong, "v5_saldo_d", x + p.get("w").getAsInt() - 2, y);
                    } else if (color.equals("#0c0c0e")) {
                        takeStage(left, wrong, screen, x, y);
                    }
                }
                case "cartao" -> {
                    String rarity = rarity(p.get("cor").getAsString());
                    take(left, wrong, (p.get("escolhido").getAsBoolean() ? "v5_minis_" : "v5_mini_") + rarity, x, y);
                    if (!left.removeIf(d -> d.id().startsWith("mini33_") && d.x() == p.get("x").getAsInt() && d.y() == p.get("y").getAsInt())) {
                        wrong.add("miniature missing at " + x + "," + y);
                    }
                }
                case "visto" -> take(left, wrong, "v5_visto", x, y);
                default -> wrong.add("unknown piece " + type);
            }
        }
        // what is drawn and is not in the reference: the middles of stretched plates and the static big sample are expected
        left.removeIf(d -> d.id().matches("(bt_[a-z]+_18|v5_saldo)_\\d+|big_.*"));
        left.forEach(d -> wrong.add("not in the reference: " + d.id() + " at " + d.x() + "," + d.y()));

        for (JsonElement element : LAYOUT.getAsJsonObject(screen).getAsJsonArray("cliques")) {
            JsonObject c = element.getAsJsonObject();
            int x = c.get("x").getAsInt(), y = c.get("y").getAsInt(), w = c.get("w").getAsInt(), h = c.get("h").getAsInt();
            var click = sheet.clickAt(x + w / 2, y + h / 2);
            boolean covered = click != null && click == sheet.clickAt(x, y + 4) && click == sheet.clickAt(x + w - 1, y + h - 5)
                    && sheet.clickAt(x - 1, y + h / 2) != click && sheet.clickAt(x + w, y + h / 2) != click
                    && sheet.clickAt(x + w / 2, y - 5) != click && sheet.clickAt(x + w / 2, y + h + 4) != click;
            if (!covered) wrong.add("click area more than 4 px off at " + x + "," + y + " " + w + "x" + h);
        }
        assertEquals("", String.join("\n", wrong), screen);
    }

    // ---- the pixels: PNG and ascent of the pack, as the client draws them (a glyph with an empty row is 1 px off)

    /** The top of a drawing's box and where its opaque pixels start and end, from the pack's font and picture. */
    private static int[] rows(Path fonts, Sheet.Placed d) {
        try {
            DialogArt art = Stream.of(GuiArt.bundled(), DialogArt.ui()).filter(a -> a.has(d.id())).findFirst().orElse(null);
            if (art == null) return null;
            Component glyph = art.glyph(d.id());
            int shift = d.y() - d.line() * 9 - art.dy(d.id()); // pixels below its line, drawn by the font _y<shift>
            String font = glyph.font().asString().substring("fearland:".length()) + (shift == 0 ? "" : "_y" + shift);
            int ch = ((TextComponent) glyph).content().codePointAt(0);
            for (JsonElement e : JsonParser.parseString(Files.readString(fonts.resolve(font + ".json"))).getAsJsonObject().getAsJsonArray("providers")) {
                JsonObject p = e.getAsJsonObject();
                if (!p.has("chars") || p.getAsJsonArray("chars").get(0).getAsString().codePointAt(0) != ch) continue;
                Path file = fonts.resolveSibling("textures").resolve(p.get("file").getAsString().substring("fearland:".length()));
                BufferedImage image = ImageIO.read(file.toFile());
                int first = -1, last = -1;
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        if (image.getRGB(x, y) >>> 24 < 26) continue;
                        if (first < 0) first = y;
                        last = y;
                    }
                }
                int top = d.line() * 9 + 7 - p.get("ascent").getAsInt();
                int height = p.get("height").getAsInt();
                return new int[]{top, top + first * height / image.getHeight(), top + (last + 1) * height / image.getHeight()};
            }
            throw new AssertionError("no provider for " + d.id() + " in " + font);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void pixels(String screen, Sheet sheet) {
        Path fonts = NexoContractTest.fonts();
        assumeTrue(fonts != null, "fearland-server not found: set FEARLAND_SERVER_DIR");
        List<String> wrong = new ArrayList<>();
        for (JsonElement element : LAYOUT.getAsJsonObject(screen).getAsJsonArray("pecas")) {
            JsonObject p = element.getAsJsonObject();
            String type = p.get("tipo").getAsString();
            if (type.equals("texto") || type.equals("retangulo") && !p.get("cor").getAsString().matches("#000|#0c0c0e")) continue;
            int x = p.get("x").getAsInt(), y = p.get("y").getAsInt();
            // the drawing that starts where the piece does (the miniature of a card sits inside it)
            Sheet.Placed drawn = sheet.placed().stream()
                    .filter(d -> d.x() == x && d.y() == y && !d.id().startsWith("mini33_")).findFirst().orElse(null);
            int[] rows = drawn == null ? null : rows(fonts, drawn);
            if (rows == null) continue; // a missing drawing is reported by the layout comparison
            // an "imagem" is the reference's own picture: its box counts, empty rows and all
            int start = type.equals("imagem") ? rows[0] : rows[1];
            if (start != y || p.has("h") && rows[2] != y + p.get("h").getAsInt()) {
                wrong.add(drawn.id() + " draws rows " + start + ".." + rows[2] + ", reference " + y + (p.has("h") ? ".." + (y + p.get("h").getAsInt()) : ""));
            }
        }
        assertEquals("", String.join("\n", wrong), screen);
    }

    /** The stage behind the big piece, colour by colour against the picture of the reference (rays included). */
    @Test
    void stageOfTheDivineBalloon() throws IOException {
        stage("02c-lugar-balao", "v5_palco_divina", new int[]{0x1F302F, 0x2B5250, 0x0F1817, 0x152928});
    }

    @Test
    void stageOfTheLegendaryHat() throws IOException {
        stage("02-lugar-chapeu", "v5_palco_lendaria", new int[]{0x332D1D, 0x4D4023, 0x615029, 0x19160E});
    }

    private static void stage(String screen, String piece, int[] background) throws IOException {
        Path fonts = NexoContractTest.fonts();
        assumeTrue(fonts != null, "fearland-server not found: set FEARLAND_SERVER_DIR");
        BufferedImage reference = ImageIO.read(LayoutReferenceTest.class.getResourceAsStream("/" + screen + ".png"));
        BufferedImage stage = ImageIO.read(fonts.resolveSibling("textures/font/cosmetics_gui/" + piece + ".png").toFile());
        int seen = 0, wrong = 0;
        for (int y = 1; y < 149; y++) {
            for (int x = 1; x < 219; x++) {
                // the reference picture has the gui at (60, 87.6), 965 px for 380
                int expected = reference.getRGB((int) (60 + (4 + x + .5) * 965 / 380), (int) (87.6 + (25 + y + .5) * 965 / 380));
                if (Arrays.stream(background).noneMatch(c -> near(c, expected))) continue; // the piece, the label
                seen++;
                if (!near(stage.getRGB(x, y), expected)) wrong++;
            }
        }
        assertTrue(seen > 3000, "background seen: " + seen);
        assertTrue(wrong < seen / 100, wrong + " of " + seen + " background pixels differ");
    }

    private static boolean near(int a, int b) {
        for (int shift = 0; shift <= 16; shift += 8) {
            if (Math.abs((a >> shift & 255) - (b >> shift & 255)) > 4) return false;
        }
        return true;
    }

    /** Whether the button 8 px left of an arrow image is a grey one. */
    private static boolean offAt(String screen, int x) {
        for (JsonElement element : LAYOUT.getAsJsonObject(screen).getAsJsonArray("pecas")) {
            JsonObject p = element.getAsJsonObject();
            if (p.get("tipo").getAsString().equals("botao") && p.get("x").getAsInt() == x && p.get("y").getAsInt() == 26) {
                return p.get("tom").getAsString().equals("off");
            }
        }
        return false;
    }

    private static String rarity(String color) {
        for (Rarity r : Rarity.values()) if (r.color().equalsIgnoreCase(color)) return r.id();
        throw new IllegalArgumentException(color);
    }

    private static void takeStage(List<Sheet.Placed> left, List<String> wrong, String screen, int x, int y) {
        // the rarity is the colour of the 1-px line at the top of the stage
        for (JsonElement element : LAYOUT.getAsJsonObject(screen).getAsJsonArray("pecas")) {
            JsonObject p = element.getAsJsonObject();
            if (p.get("tipo").getAsString().equals("retangulo") && p.get("h").getAsInt() == 1) {
                take(left, wrong, "v5_palco_" + rarity(p.get("cor").getAsString()), x, y);
                return;
            }
        }
        wrong.add("the reference stage has no line");
    }

    private static void take(List<Sheet.Placed> left, List<String> wrong, String id, int x, int y) {
        if (!left.remove(left.stream().filter(d -> d.id().equals(id) && d.x() == x && d.y() == y).findFirst().orElse(null))) {
            String found = left.stream().filter(d -> d.id().equals(id)).map(d -> d.x() + "," + d.y()).findFirst().orElse("nowhere");
            wrong.add(id + " at " + x + "," + y + ": found " + found);
        }
    }

    private static void text(List<Text> texts, List<String> wrong, String text, int x, int y, String color, boolean shadow) {
        for (Text t : texts) {
            if (!t.text().equals(text)) continue;
            if (t.x() != x || t.y() != y || color != null && !color.equalsIgnoreCase(t.color()) || t.shadow() != shadow) {
                wrong.add("text " + text + " at " + x + "," + y + " " + color + ": found " + t);
            }
            return;
        }
        wrong.add("text missing: " + text);
    }

    private static final Pattern SHIFT = Pattern.compile("_t([1-8])$");

    /** The texts of the sheet with their place: Sheet.placed() only tells the drawings. */
    private static List<Text> texts(Sheet sheet) {
        List<Text> out = new ArrayList<>();
        try {
            var field = Sheet.class.getDeclaredField("lines");
            field.setAccessible(true);
            List<?> lines = (List<?>) field.get(sheet);
            for (int line = 0; line < lines.size(); line++) {
                for (Object piece : (List<?>) lines.get(line)) {
                    var x = piece.getClass().getDeclaredMethod("x");
                    var component = piece.getClass().getDeclaredMethod("component");
                    x.setAccessible(true);
                    component.setAccessible(true);
                    if (!(component.invoke(piece) instanceof TextComponent t) || t.content().isEmpty()
                            || t.content().codePoints().anyMatch(cp -> cp >= 0xE000 && cp <= 0xF8FF)) continue;
                    Component c = t;
                    Matcher shift = SHIFT.matcher(c.font() == null ? "" : c.font().asString());
                    var shadow = c.shadowColor();
                    out.add(new Text(t.content(), (int) x.invoke(piece), line * 9 + (shift.find() ? Integer.parseInt(shift.group(1)) : 0),
                            c.color() == null ? "" : c.color().asHexString(), shadow == null || shadow.alpha() > 0));
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        return out;
    }
}
