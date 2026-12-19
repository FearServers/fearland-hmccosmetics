package com.hibiscusmc.hmccosmetics.fearland.service;

import br.fearland.vip.paper.service.VipInfo;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VipAccessTest {

    static final UUID PLAYER = UUID.randomUUID();

    /** A VIP plugin that records the selections and answers them with {@code answer}. */
    static final class Vip implements VipInfo {
        final String rank;
        final List<String> selected = new ArrayList<>();
        CompletionStage<Boolean> answer = CompletableFuture.completedFuture(true);

        Vip(String rank) {
            this.rank = rank;
        }

        @Override public boolean hasVip(UUID player) { return rank != null; }
        @Override public Optional<String> activeRank(UUID player) { return Optional.ofNullable(rank); }
        @Override public boolean permanent(UUID player) { return false; }
        @Override public Optional<Duration> remaining(UUID player) { return Optional.empty(); }

        @Override public CompletionStage<Boolean> selectTag(UUID player, String tag) {
            selected.add(tag);
            return answer;
        }
    }

    @Test
    void ultraNeedsTheActiveUltraVip() {
        assertTrue(VipAccess.ultra(Optional.of(new Vip("ultra")), PLAYER, () -> false));
        assertFalse(VipAccess.ultra(Optional.of(new Vip("elite")), PLAYER, () -> true));
        assertFalse(VipAccess.ultra(Optional.of(new Vip(null)), PLAYER, () -> true)); // an expired Ultra keeps no perk
    }

    @Test
    void withoutTheVipPluginThePermissionDecides() {
        assertTrue(VipAccess.ultra(Optional.empty(), PLAYER, () -> true));
        assertFalse(VipAccess.ultra(Optional.empty(), PLAYER, () -> false));
        VipAccess.select(Optional.empty(), PLAYER, "ultra1", Logger.getAnonymousLogger()); // nothing to call, no failure
    }

    @Test
    void rankGroupComesFromThePermissionOrTheActiveVip() {
        assertTrue(VipAccess.inGroup(Optional.of(new Vip("elite")), PLAYER, "elite", () -> false));
        assertFalse(VipAccess.inGroup(Optional.of(new Vip("elite")), PLAYER, "ultra", () -> false));
        assertTrue(VipAccess.inGroup(Optional.empty(), PLAYER, "mod", () -> true));
    }

    @Test
    void selectionAndClearReachTheVipPlugin() {
        Vip vip = new Vip("ultra");
        VipAccess.select(Optional.of(vip), PLAYER, "ultra1", Logger.getAnonymousLogger());
        VipAccess.select(Optional.of(vip), PLAYER, null, Logger.getAnonymousLogger());
        assertEquals(java.util.Arrays.asList("ultra1", null), vip.selected);
    }

    @Test
    void refusalsAndFailuresAreLoggedNotThrown() {
        List<LogRecord> records = new ArrayList<>();
        Logger log = Logger.getAnonymousLogger();
        log.setUseParentHandlers(false);
        log.addHandler(new Handler() {
            @Override public void publish(LogRecord record) { records.add(record); }
            @Override public void flush() { }
            @Override public void close() { }
        });
        Vip vip = new Vip("ultra");
        vip.answer = CompletableFuture.completedFuture(false);
        VipAccess.select(Optional.of(vip), PLAYER, "ultra1", log);
        VipAccess.select(Optional.of(vip), PLAYER, null, log); // a refused clear is expected without Ultra
        assertEquals(1, records.size());
        vip.answer = CompletableFuture.failedFuture(new IllegalStateException("proxy"));
        VipAccess.select(Optional.of(vip), PLAYER, "ultra1", log);
        assertEquals(2, records.size());
    }
}
