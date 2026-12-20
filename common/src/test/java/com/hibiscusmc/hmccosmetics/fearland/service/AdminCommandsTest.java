package com.hibiscusmc.hmccosmetics.fearland.service;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminCommandsTest {

    static AdminCommands.Parsed parse(String... args) {
        return AdminCommands.parse(args);
    }

    @Test
    void simpleSubcommands() {
        assertEquals(AdminCommands.Kind.REROLL, parse("reroll").kind());
        assertEquals(AdminCommands.Kind.AUTOMATIC, parse("AUTOMATICO").kind());
        assertEquals(AdminCommands.Kind.STATUS, parse("status").kind());
        assertEquals(AdminCommands.Kind.RELOAD, parse("recarregar").kind());
        assertEquals(AdminCommands.Kind.INVALID, parse("reroll", "extra").kind());
    }

    @Test
    void forceNeedsASlotFromOneToFourAndAnId() {
        AdminCommands.Parsed ok = parse("forcar", "3", "aura_x");
        assertEquals(AdminCommands.Kind.FORCE, ok.kind());
        assertEquals(3, ok.slot());
        assertEquals("aura_x", ok.id());
        for (String[] bad : new String[][]{{"forcar"}, {"forcar", "3"}, {"forcar", "0", "x"}, {"forcar", "5", "x"}, {"forcar", "dois", "x"}, {"forcar", "1", "x", "y"}}) {
            AdminCommands.Parsed parsed = parse(bad);
            assertEquals(AdminCommands.Kind.INVALID, parsed.kind(), String.join(" ", bad));
            assertNotNull(parsed.error());
        }
    }

    @Test
    void vitrineNeedsExactlyFourIds() {
        AdminCommands.Parsed ok = parse("vitrine", "a", "b", "c", "d");
        assertEquals(AdminCommands.Kind.SET, ok.kind());
        assertEquals(List.of("a", "b", "c", "d"), ok.ids());
        assertEquals(AdminCommands.Kind.INVALID, parse("vitrine", "a", "b", "c").kind());
        assertEquals(AdminCommands.Kind.INVALID, parse("vitrine", "a", "b", "c", "d", "e").kind());
    }

    @Test
    void emptyAndUnknownAreInvalid() {
        assertEquals(AdminCommands.Kind.INVALID, parse().kind());
        assertEquals(AdminCommands.Kind.INVALID, parse("apagar").kind());
    }

    @Test
    void tabCompletion() {
        List<String> ids = List.of("aura_a", "aura_b", "rastro_c", "salto_d");
        assertEquals(List.of("reroll", "recarregar"), AdminCommands.complete(new String[]{"re"}, ids));
        assertEquals(List.of("1", "2", "3", "4"), AdminCommands.complete(new String[]{"forcar", ""}, ids));
        assertEquals(List.of("aura_a", "aura_b"), AdminCommands.complete(new String[]{"forcar", "2", "aura"}, ids));
        assertEquals(List.of(), AdminCommands.complete(new String[]{"forcar", "2", "aura_a", ""}, ids));
        assertEquals(List.of("aura_b", "rastro_c", "salto_d"), AdminCommands.complete(new String[]{"vitrine", "aura_a", ""}, ids)); // no repeats
        assertEquals(List.of(), AdminCommands.complete(new String[]{"status", ""}, ids));
    }

    @Test
    void timeLeft() {
        assertEquals("2d 3h", AdminCommands.left(Duration.ofHours(51)));
        assertEquals("5h 30min", AdminCommands.left(Duration.ofMinutes(330)));
        assertEquals("12min", AdminCommands.left(Duration.ofMinutes(12)));
        assertEquals("0s", AdminCommands.left(Duration.ofSeconds(-5)));
        assertTrue(AdminCommands.error("<b>x").toString().contains("<b>x")); // user text is escaped, not parsed
    }
}
