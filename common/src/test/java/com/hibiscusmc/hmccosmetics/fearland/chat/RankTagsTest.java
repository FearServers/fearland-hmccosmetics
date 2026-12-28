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
    void eachPlayerWearsOnlyTheirOwnRank() {
        assertEquals(Set.of("mod"), allowed("mod"));
        // LuckPerms reports inherited groups too: the highest one is the player's rank
        assertEquals(Set.of("gerente"), allowed("gerente", "admin", "coord", "mod", "ajudante"));
        assertEquals(Set.of("suporte"), allowed("ajudante")); // the tag keeps its id, the group is ajudante
        assertEquals(Set.of("promotor"), allowed("promotor"));
        assertTrue(allowed().isEmpty());
    }

    @Test
    void eachLadderIsIndependent() {
        assertEquals(Set.of("admin", "ultra"), allowed("admin", "mod", "ultra", "elite"));
        assertEquals(Set.of("admin"), allowed("admin", "elite", "vip"));
    }

    @Test
    void devWearsAnyRankExceptEliteMvpAndVip() {
        assertEquals(Set.of("dev", "gerente", "admin", "coord", "mod", "suporte", "staff", "promotor", "ultra"),
            allowed("dev"));
    }

    @Test
    void eliteMvpAndVipVariantsAreNeverWearable() {
        for (String group : List.of("elite", "mvp", "vip")) assertTrue(allowed(group).isEmpty(), group);
        assertEquals(Set.of("ultra"), allowed("ultra", "elite", "mvp", "vip"));
        // a configured ladder cannot bring them back
        assertTrue(RankTags.allowed("vip"::equals, List.of(List.of("vip", "elite", "mvp"))).isEmpty());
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
    void theBackendRefusesOnlyTheEliteMvpAndVipVariants() {
        for (String id : java.util.List.of("elite", "mvp", "vip")) {
            assertTrue(RankTags.unwearable(RankTags.rank(id)), id);
        }
        assertFalse(RankTags.unwearable(RankTags.rank("ultra")));
        assertFalse(RankTags.unwearable(RankTags.rank("dev")));
        assertFalse(RankTags.unwearable(null));
    }

    @Test
    void theSuffixNameTakesTheTagEffectColour() {
        assertEquals("<#54406C>", RankTags.suffix("#54406c"));
        assertNull(RankTags.suffix("#123456"));
        assertEquals("<#584080>Ana</#584080>", RankTags.recolorSuffix(
            "<gradient:#F07A0E:#F7AA64:#F07A0E>%player_name%</gradient>", "<#584080>", "Ana"));
        assertEquals("<#54406C>Ana</#54406C>", RankTags.recolorSuffix("", "<#54406C>", "Ana"));
        assertEquals("<gradient:#F07A0E>%player_name%</gradient>",
            RankTags.recolorSuffix("<gradient:#F07A0E>%player_name%</gradient>", null, "Ana"));
    }

    @Test
    void noOldColourOrLegacyCodeSurvivesUnderTheEffect() {
        assertEquals("<#584088>Ana</#584088>", RankTags.recolorSuffix("&f%player_name%", "<#584088>", "Ana"));
        assertEquals("<#584088><bold>Ana</bold></#584088>", RankTags.recolorSuffix(
            "§x§f§f§0§0§0§0<red><bold><gradient:#000000:#FFFFFF>%player_name%</gradient></bold></red>&#FF0000",
            "<#584088>", "Ana"));
        assertEquals("<gradient:#A:#B>Ana</gradient>", RankTags.recolorSuffix("&f%player_name%", "<gradient:#A:#B>", "Ana"));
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
