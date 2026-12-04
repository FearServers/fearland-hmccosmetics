package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.Card;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DialogConfigDefaultsTest {

    @Test
    void anOlderInstalledFileFallsBackToTheJarDefaults(@TempDir Path dir) throws Exception {
        File file = dir.resolve("dialog.yml").toFile();
        Files.writeString(file.toPath(), "texts:\n  title: \"Cosméticos\"\n"); // written before slots and cards existed
        DialogConfig config = DialogConfig.load(file);
        assertEquals("Chapéu ou máscara", config.slotLabel(CosmeticSlot.HELMET));
        assertEquals(DialogConfig.bundled().slotLabel(CosmeticSlot.MOUNT), config.slotLabel(CosmeticSlot.MOUNT));
        for (Card card : Card.values()) assertFalse(config.description(card).isEmpty(), card.name());
    }
}
