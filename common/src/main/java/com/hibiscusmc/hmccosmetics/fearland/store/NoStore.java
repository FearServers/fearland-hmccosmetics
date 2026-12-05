package com.hibiscusmc.hmccosmetics.fearland.store;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The store when no PostgreSQL pool is configured: unavailable, every call fails with a clear message. */
public final class NoStore implements CosmeticStore {

    private final String reason;

    public NoStore(@NotNull String reason) {
        this.reason = reason;
    }

    @Override
    public boolean available() {
        return false;
    }

    private StoreException off() {
        return new StoreException("FearLand Cosmetics store is off: " + reason, null);
    }

    @Override
    public @NotNull Set<String> owned(@NotNull UUID player) {
        throw off();
    }

    @Override
    public boolean grant(@NotNull UUID player, @NotNull String cosmeticId, @NotNull String source) {
        throw off();
    }

    @Override
    public int grantAll(@NotNull UUID player, @NotNull Collection<String> cosmeticIds, @NotNull String source) {
        throw off();
    }

    @Override
    public void touch(@NotNull UUID player, @NotNull String name) {
        throw off();
    }

    @Override
    public @NotNull Map<Integer, List<String>> presets(@NotNull UUID player) {
        throw off();
    }

    @Override
    public void savePreset(@NotNull UUID player, int slot, @NotNull List<String> cosmeticIds) {
        throw off();
    }

    @Override
    public @NotNull Set<Integer> unlockedSlots(@NotNull UUID player) {
        throw off();
    }

    @Override
    public boolean unlockSlot(@NotNull UUID player, int slot) {
        throw off();
    }

    @Override
    public @NotNull List<RankRow> totals(@NotNull java.util.Collection<String> catalogIds) {
        throw off();
    }
}
