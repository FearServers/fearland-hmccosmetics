package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.model.Capsule;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the server remembers of each online player: owned cosmetics, saved presets and unlocked preset slots, loaded
 * from the store when the player joins. A cosmetic is owned when its row is here or its origin is {@code gratis}.
 * Until a player is loaded nothing but the free cosmetics counts as owned.
 */
public final class Ownership {

    /** One player's data; the collections are thread-safe because the GUI, the chat thread and the store tasks read them. */
    public static final class Player {
        final Set<String> owned = ConcurrentHashMap.newKeySet();
        final Map<Integer, List<String>> presets = new ConcurrentHashMap<>();
        final Set<Integer> slots = ConcurrentHashMap.newKeySet();
        final Map<String, Capsule> capsules = new ConcurrentHashMap<>();

        public Player(@NotNull Set<String> owned, @NotNull Map<Integer, List<String>> presets, @NotNull Set<Integer> slots) {
            this.owned.addAll(owned);
            this.presets.putAll(presets);
            this.slots.addAll(slots);
        }
    }

    private final Map<UUID, Player> players = new ConcurrentHashMap<>();

    /** Granted while a load was reading: its snapshot may be older than the row. */
    private final Map<UUID, Set<String>> late = new HashMap<>();

    /** A load of this player is about to read the store. */
    public synchronized void loading(@NotNull UUID uuid) {
        late.put(uuid, new HashSet<>());
    }

    /** Publishes what a load read, plus what was granted since it began. */
    public synchronized void put(@NotNull UUID uuid, @NotNull Player player) {
        Set<String> granted = late.remove(uuid);
        if (granted != null) player.owned.addAll(granted);
        players.put(uuid, player);
    }

    public synchronized void forget(@NotNull UUID uuid) {
        late.remove(uuid);
        players.remove(uuid);
    }

    public synchronized void clear() {
        late.clear();
        players.clear();
    }

    public boolean loaded(@NotNull UUID uuid) {
        return players.containsKey(uuid);
    }

    /** Owned = a row, a free cosmetic, or hours of a capsule left. */
    public boolean owns(@NotNull UUID uuid, @NotNull CatalogEntry entry) {
        if (entry.free()) return true;
        Player player = players.get(uuid);
        return player != null && (player.owned.contains(entry.id())
            || player.capsules.getOrDefault(entry.id(), Capsule.NONE).seconds() > 0);
    }

    /** True if the player has a row for the id (free cosmetics without a row do not count). */
    public boolean hasRow(@NotNull UUID uuid, @NotNull String id) {
        Player player = players.get(uuid);
        return player != null && player.owned.contains(id);
    }

    public int count(@NotNull UUID uuid, @NotNull List<CatalogEntry> entries) {
        int n = 0;
        for (CatalogEntry entry : entries) if (owns(uuid, entry)) n++;
        return n;
    }

    public synchronized void addOwned(@NotNull UUID uuid, @NotNull String id) {
        Set<String> granted = late.get(uuid);
        if (granted != null) granted.add(id);
        Player player = players.get(uuid);
        if (player != null) player.owned.add(id);
    }

    public @Nullable Player get(@NotNull UUID uuid) {
        return players.get(uuid);
    }

    public @NotNull List<String> preset(@NotNull UUID uuid, int slot) {
        Player player = players.get(uuid);
        List<String> saved = player == null ? null : player.presets.get(slot);
        return saved == null ? List.of() : new ArrayList<>(saved);
    }

    public boolean slotUnlocked(@NotNull UUID uuid, int slot) {
        if (slot <= 2) return true;
        Player player = players.get(uuid);
        return player != null && player.slots.contains(slot);
    }
}
