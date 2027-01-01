package com.hibiscusmc.hmccosmetics.fearland.service;

import br.fearland.cosmetics.api.CosmeticGrants;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.function.Consumer;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * {@link CosmeticGrants} for the plugins that give cosmetics (crates). It reads the database, so it answers for offline
 * players too; with the store down the futures fail, which is never read as "has nothing".
 */
final class Grants implements CosmeticGrants {

    private final Function<String, Optional<CatalogEntry>> catalog;
    private final Supplier<CosmeticStore> store;
    private final Ownership ownership;
    private final Executor executor;
    private final Function<String, ItemStack> item;
    private final Supplier<Map<String, Duration>> capsules;
    private final Consumer<UUID> capsulesChanged;

    Grants(Function<String, Optional<CatalogEntry>> catalog, Supplier<CosmeticStore> store, Ownership ownership,
           Executor executor, Function<String, ItemStack> item) {
        this(catalog, store, ownership, executor, item, Map::of, uuid -> {});
    }

    Grants(Function<String, Optional<CatalogEntry>> catalog, Supplier<CosmeticStore> store, Ownership ownership,
           Executor executor, Function<String, ItemStack> item, Supplier<Map<String, Duration>> capsules,
           Consumer<UUID> capsulesChanged) {
        this.capsules = capsules;
        this.capsulesChanged = capsulesChanged;
        this.catalog = catalog;
        this.store = store;
        this.ownership = ownership;
        this.executor = executor;
        this.item = item;
    }

    @Override
    public @NotNull CompletableFuture<Set<String>> owned(@NotNull UUID player, @NotNull Collection<String> ids) {
        Set<String> asked = new HashSet<>();
        Set<String> free = new HashSet<>();
        for (String id : ids) {
            catalog.apply(id).ifPresent(entry -> (entry.free() ? free : asked).add(id));
        }
        return CompletableFuture.supplyAsync(() -> {
            asked.retainAll(store.get().owned(player));
            asked.addAll(free);
            return Set.copyOf(asked);
        }, executor);
    }

    @Override
    public @NotNull CompletableFuture<Grant> grant(@NotNull UUID player, @NotNull String id, @NotNull UUID operation) {
        Optional<CatalogEntry> entry = catalog.apply(id);
        return CompletableFuture.supplyAsync(() -> {
            CosmeticStore db = store.get();
            // an operation that ran answers as it did, whatever the catalog says now
            Grant result = db.grantResult(operation).orElseGet(() -> entry.isEmpty() ? Grant.UNKNOWN
                    : db.grantOnce(player, id, entry.get().free(), operation));
            if (result == Grant.GRANTED) ownership.addOwned(player, id);
            return result;
        }, executor);
    }

    @Override
    public @NotNull Map<String, Duration> capsules() {
        return capsules.get();
    }

    @Override
    public @NotNull CompletableFuture<Grant> grantCapsule(@NotNull UUID player, @NotNull String id, @NotNull UUID operation) {
        boolean known = capsules.get().containsKey(id);
        return CompletableFuture.supplyAsync(() -> {
            Grant result = store.get().grantCapsule(player, id, known, operation);
            if (result == Grant.GRANTED) capsulesChanged.accept(player);
            return result;
        }, executor);
    }

    @Override
    public @NotNull Optional<Info> info(@NotNull String id) {
        return catalog.apply(id).map(entry -> new Info(entry.name(), entry.rarity(), item.apply(id)));
    }
}
