package com.hibiscusmc.hmccosmetics.fearland.skin;

import br.fearland.paper.dialog.PlayerSkins;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore.SavedPlayer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetworkSkinsTest {

    private static final NetworkSkins.Texture APPLIED = new NetworkSkins.Texture("https://textures.minecraft.net/texture/applied", false);
    private static final NetworkSkins.Texture KEPT = new NetworkSkins.Texture("https://textures.minecraft.net/texture/kept", true);
    private static final NetworkSkins.Texture MOJANG = new NetworkSkins.Texture("https://textures.minecraft.net/texture/mojang", false);

    private static final UUID PREMIUM = UUID.randomUUID();
    private static final UUID OFFLINE = UUID.nameUUIDFromBytes("OfflinePlayer:Cracked".getBytes());

    private static final class Fake implements NetworkSkins.Source {
        final Map<UUID, NetworkSkins.Texture> online = new HashMap<>();
        final Map<UUID, SavedPlayer> saved = new HashMap<>();
        final Map<UUID, NetworkSkins.Texture> mojang = new HashMap<>();
        final Map<String, UUID> accounts = new HashMap<>();
        final List<String> calls = new ArrayList<>();
        boolean downloadFails;

        @Override
        public Optional<NetworkSkins.Texture> online(UUID player) {
            return Optional.ofNullable(online.get(player));
        }

        @Override
        public Optional<SavedPlayer> saved(UUID player) {
            return Optional.ofNullable(saved.get(player));
        }

        @Override
        public Optional<NetworkSkins.Texture> mojang(UUID account) {
            calls.add("mojang " + account);
            return Optional.ofNullable(mojang.get(account));
        }

        @Override
        public Optional<UUID> account(String name) {
            calls.add("account " + name);
            return Optional.ofNullable(accounts.get(name));
        }

        @Override
        public PlayerSkins.Skin download(NetworkSkins.Texture texture) {
            calls.add("download " + texture.url().substring(texture.url().lastIndexOf('/') + 1));
            if (downloadFails) throw new IllegalStateException("down");
            return new PlayerSkins.Skin(new int[64 * 64], 64, texture.slim());
        }
    }

    private final Fake fake = new Fake();
    private long now = 1_000_000;
    private final NetworkSkins skins = new NetworkSkins(fake, Runnable::run, () -> now);

    @Test
    void anOnlinePlayerWearsWhatTheProxyApplied() {
        fake.online.put(PREMIUM, APPLIED);
        fake.saved.put(PREMIUM, new SavedPlayer("Prem", KEPT.url(), true));
        skins.apply(PREMIUM).join();
        assertEquals(List.of("download applied"), fake.calls);
    }

    @Test
    void anOfflinePlayerWearsTheSavedTexture() {
        fake.saved.put(OFFLINE, new SavedPlayer("Cracked", KEPT.url(), true));
        assertTrue(skins.apply(OFFLINE).join().slim());
        assertEquals(List.of("download kept"), fake.calls);
    }

    @Test
    void aPremiumAccountNeverSeenHereComesFromMojang() {
        fake.mojang.put(PREMIUM, MOJANG);
        skins.apply(PREMIUM).join();
        assertEquals(List.of("mojang " + PREMIUM, "download mojang"), fake.calls);
    }

    @Test
    void anOfflineUuidGoesByNameAndNeverAsksForItself() {
        UUID account = UUID.randomUUID();
        fake.saved.put(OFFLINE, new SavedPlayer("Cracked", null, false));
        fake.accounts.put("Cracked", account);
        fake.mojang.put(account, MOJANG);
        skins.apply(OFFLINE).join();
        assertEquals(List.of("account Cracked", "mojang " + account, "download mojang"), fake.calls);
    }

    @Test
    void aPlayerNobodyKnowsIsNotAskedAgainForAWhile() {
        fake.saved.put(OFFLINE, new SavedPlayer("Cracked", null, false));
        assertThrows(RuntimeException.class, () -> skins.apply(OFFLINE).join());
        assertThrows(RuntimeException.class, () -> skins.apply(OFFLINE).join());
        assertEquals(List.of("account Cracked"), fake.calls);
        now += NetworkSkins.UNKNOWN_MILLIS + 1;
        assertThrows(RuntimeException.class, () -> skins.apply(OFFLINE).join());
        assertEquals(2, fake.calls.size());
    }

    @Test
    void theDecodedSkinIsSharedByTexture() {
        UUID other = UUID.randomUUID();
        fake.online.put(PREMIUM, APPLIED);
        fake.online.put(other, APPLIED);
        assertSame(skins.apply(PREMIUM).join(), skins.apply(other).join());
        assertEquals(List.of("download applied"), fake.calls);
    }

    @Test
    void theTextureCacheHasALimitAndForgetsFailures() {
        fake.online.put(PREMIUM, APPLIED);
        PlayerSkins.Skin first = skins.apply(PREMIUM).join();
        for (int i = 0; i < NetworkSkins.MAX_CACHED; i++) {
            fake.online.put(OFFLINE, new NetworkSkins.Texture("https://textures.minecraft.net/texture/" + i, false));
            skins.apply(OFFLINE).join();
        }
        assertNotSame(first, skins.apply(PREMIUM).join());

        NetworkSkins.Texture flaky = new NetworkSkins.Texture("https://textures.minecraft.net/texture/flaky", false);
        fake.online.put(PREMIUM, flaky);
        fake.downloadFails = true;
        assertThrows(RuntimeException.class, () -> skins.apply(PREMIUM).join());
        fake.downloadFails = false;
        skins.apply(PREMIUM).join();
    }

    @Test
    void mojangLookupsHaveABudgetPerMinute() {
        for (int i = 0; i < NetworkSkins.LOOKUPS_PER_MINUTE + 20; i++) {
            UUID id = UUID.randomUUID();
            assertThrows(RuntimeException.class, () -> skins.apply(id).join());
        }
        assertEquals(NetworkSkins.LOOKUPS_PER_MINUTE, fake.calls.size());
        now += 60_000;
        assertThrows(RuntimeException.class, () -> skins.apply(UUID.randomUUID()).join());
        assertEquals(NetworkSkins.LOOKUPS_PER_MINUTE + 1, fake.calls.size());
    }

    @Test
    void aFullQueueFailsTheLoadInsteadOfBlocking() {
        NetworkSkins full = new NetworkSkins(fake, run -> {
            throw new RejectedExecutionException("full");
        }, () -> now);
        assertTrue(full.apply(PREMIUM).isCompletedExceptionally());
    }
}
