package com.hibiscusmc.hmccosmetics.fearland.chat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class UltraTagsTest {

    @Test
    void anUltraTagOnlyTakesThePlaceOfAnotherUltraTag() {
        String ametista = UltraTags.glyph("ultra5");
        assertEquals(ametista, UltraTags.over("\uA493", ametista));
        assertNull(UltraTags.over("\uA49E", ametista), "a promoter keeps the tag, so the name and the text keep its color");
        assertNull(UltraTags.over("", ametista));
        assertNull(UltraTags.over("\uA493", null));
    }
}
