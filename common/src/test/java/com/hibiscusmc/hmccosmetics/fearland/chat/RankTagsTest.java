package com.hibiscusmc.hmccosmetics.fearland.chat;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankTagsTest {

    private static Set<String> allowed(String... groups) {
        Set<String> held = Set.of(groups);
        return RankTags.allowed(held::contains, RankTags.DEFAULT_LADDERS);
    }

    @Test
    void aModSeesModAndEveryStaffRankBelowButNothingAbove() {
        Set<String> mod = allowed("mod");
        assertEquals(List.of("mod", "suporte", "staff", "promotor"), List.copyOf(mod));
        assertFalse(mod.contains("coord"));
        assertFalse(mod.contains("vip"), "a staff rank opens no VIP tag");
    }

    @Test
    void eachLadderIsIndependent() {
        // LuckPerms reports inherited groups too: the highest one decides
        Set<String> both = allowed("admin", "mod", "elite", "vip");
        assertTrue(both.containsAll(List.of("admin", "coord", "mod", "suporte", "staff", "promotor", "elite", "mvp", "vip")));
        assertFalse(both.contains("ultra"));
        assertFalse(both.contains("gerente"));
    }

    @Test
    void aMemberSeesNoneAndAPromotorOnlyPromotor() {
        assertTrue(allowed().isEmpty());
        assertEquals(Set.of("promotor"), allowed("pro"));
        assertEquals(Set.of("vip"), allowed("vip"));
    }

    @Test
    void theGenericStaffTagNeedsARankAboveIt() {
        assertTrue(allowed("suporte").contains("staff"));
        assertFalse(allowed("pro").contains("staff"));
    }

    @Test
    void renderReplacesTheRankTagWithTheBaseGlyphInTheEffectColor() {
        RankTags.Rank mod = RankTags.rank("mod");
        assertEquals("<#584088>\uA4A4</#584088>", RankTags.render("\uA48E", mod, "#584088"));
        // an Ultra variant prefix (priority 14) and staff tags are replaced as well; other text stays
        assertEquals("<#54406C>\uA4A4</#54406C> x", RankTags.render("\uA49B x", mod, "#54406C"));
        // a prefix without a tag gets the tag first
        assertEquals("<#584088>\uA4A4</#584088>", RankTags.render("", mod, "#584088"));
    }

    @Test
    void chatChannelIconsBetweenTheBaseGlyphsAreNotTags() {
        for (int c = 0xA4A7; c <= 0xA4AD; c++) assertFalse(RankTags.isTag(c), Integer.toHexString(c));
        assertTrue(RankTags.isTag(0xA4AE));
        assertTrue(RankTags.isTag(0xA437));
    }

    @Test
    void theSuffixNameTakesTheTagEffectColour() {
        String cookie = RankTags.suffix("#54406c");
        assertEquals("<gradient:#FFF0B3:#E8A33D:#FFF0B3>", cookie);
        assertNull(RankTags.suffix("#123456"));
        assertEquals("<gradient:#FFE08A:#FF7A2E:#FF3B1F>Ana</gradient>", RankTags.recolorSuffix(
            "<gradient:#F07A0E:#F7AA64:#F07A0E>%player_name%</gradient>",
            "<gradient:#FFE08A:#FF7A2E:#FF3B1F>", "Ana"));
        assertEquals("<gradient:#FFF0B3:#E8A33D:#FFF0B3>Ana</gradient>",
            RankTags.recolorSuffix("", cookie, "Ana"));
        assertEquals("<gradient:#F07A0E>%player_name%</gradient>",
            RankTags.recolorSuffix("<gradient:#F07A0E>%player_name%</gradient>", null, "Ana"));
    }

    @Test
    void onlyAnExactHexIsAnEffect() {
        assertEquals("#54406C", RankTags.effect(" #54406c "));
        assertNull(RankTags.effect("<#54406C>"));
        assertNull(RankTags.effect("red"));
        assertNull(RankTags.effect(null));
        assertNull(RankTags.rank("dono"));
    }
}
