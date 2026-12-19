package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.chat.RankTags;
import br.fearland.core.Services;
import br.fearland.vip.paper.service.VipInfo;

import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetics;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.Permissions;
import com.hibiscusmc.hmccosmetics.fearland.catalog.Catalog;
import com.hibiscusmc.hmccosmetics.fearland.catalog.CatalogReader;
import com.hibiscusmc.hmccosmetics.fearland.economy.EconomyGateway;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.EquipResult;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.PresetView;
import com.hibiscusmc.hmccosmetics.fearland.model.PurchaseResult;
import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import com.hibiscusmc.hmccosmetics.fearland.model.Group;
import com.hibiscusmc.hmccosmetics.fearland.preview.ChatPreview;
import com.hibiscusmc.hmccosmetics.fearland.preview.PreviewService;
import com.hibiscusmc.hmccosmetics.fearland.effect.ViewerPrefs;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore.RankRow;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import com.hibiscusmc.hmccosmetics.user.CosmeticUsers;
import me.lojosho.shaded.configurate.ConfigurationNode;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The backend of the FearLand Cosmetics GUI. Ownership comes from the store (cached per online player), purchases from
 * {@link Purchases}, equipment from HMCC's {@link CosmeticUser}. Everything the GUI can do is validated here again.
 * Methods that touch Bukkit or the user (toggle, preset apply, preview, state) must be called on the main thread;
 * the futures complete on a store thread.
 */
public final class CosmeticsServiceImpl implements CosmeticsService, OwnershipGate.Delegate {

    private static final long RANKING_TTL_MS = 60_000;

    private final Plugin plugin;
    private final Logger log;
    private final Supplier<CosmeticStore> store;
    private final EconomyGateway economy;
    private final ExecutorService executor;
    private final java.util.Map<UUID, ViewerPrefs.Prefs> unsaved = new java.util.concurrent.ConcurrentHashMap<>();
    private final ExecutorService purchaseExecutor;
    private final Supplier<Instant> clock;
    private final Ownership ownership = new Ownership();
    private final Purchases purchases;
    private final ShowcaseAdminService admin;
    private final Set<UUID> online = ConcurrentHashMap.newKeySet();
    private final java.util.concurrent.atomic.AtomicBoolean legacyWarned = new java.util.concurrent.atomic.AtomicBoolean();

    private volatile Catalog catalog;
    private volatile Supplier<ShowcaseSchedule> schedule = () -> null;
    private volatile ShowcaseSchedule showcaseSchedule;

    private volatile List<RankRow> rankingRows;
    private volatile long rankingAt;
    private volatile int rankingGeneration;
    private CompletableFuture<List<RankRow>> rankingInFlight;

    public CosmeticsServiceImpl(@NotNull Plugin plugin, @NotNull Supplier<CosmeticStore> store, @NotNull EconomyGateway economy,
                                @NotNull ExecutorService executor, @NotNull ExecutorService purchaseExecutor,
                                @NotNull Supplier<Instant> clock) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.store = store;
        this.economy = economy;
        this.executor = executor;
        this.purchaseExecutor = purchaseExecutor;
        this.clock = clock;
        this.purchases = new Purchases(store, economy, ownership, log, this::invalidateRanking);
        this.admin = new ShowcaseAdminService(store, executor, clock, this::scheduleNow,
            id -> entry(id).map(CatalogEntry::sold).orElse(false), log);
    }

    /** The admin of the rotating Vitrine (shared state in PostgreSQL); {@link #showcase} already uses it. */
    public @NotNull ShowcaseAdminService admin() {
        return admin;
    }

    @Override
    public @NotNull ShowcaseAdminService showcaseAdmin() {
        return admin;
    }

    /** Installs the supplier that rebuilds the Vitrine schedule from {@code shop.yml}; called on start and on reload. */
    public void shop(@NotNull Supplier<ShowcaseSchedule> supplier) {
        this.schedule = supplier;
        this.showcaseSchedule = null;
    }

    /** After {@code /cosmetics reload}: the catalog and the Vitrine are read again. */
    public void reload() {
        catalog = null;
        showcaseSchedule = null;
        invalidateRanking(); // the Top counts the ids of the catalog
    }

    public void quit(@NotNull UUID uuid) {
        online.remove(uuid);
        ownership.forget(uuid);
        ViewerPrefs.forget(uuid);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> effectPrefs(@NotNull Player player, @NotNull ViewerPrefs.Prefs prefs) {
        UUID uuid = player.getUniqueId();
        ViewerPrefs.set(uuid, prefs);
        CosmeticStore db = store.get();
        if (!db.available()) return CompletableFuture.completedFuture(false);
        unsaved.put(uuid, prefs);
        return CompletableFuture.supplyAsync(() -> {
            synchronized (unsaved) { // two quick changes: the writes are serial and the latest wins
                ViewerPrefs.Prefs latest = unsaved.remove(uuid);
                if (latest != null) db.saveSettings(uuid, latest);
            }
            return true;
        }, executor).exceptionally(error -> {
            log.warning("Effect preferences of " + uuid + " not saved: " + error.getMessage());
            return false;
        });
    }

    public void shutdown() {
        online.clear();
        ownership.clear();
    }

    // ---- catalog

    private @NotNull Catalog current() {
        Catalog snapshot = catalog;
        if (snapshot != null) return snapshot;
        List<Catalog.Sorted> items = new ArrayList<>();
        for (Cosmetic cosmetic : Cosmetics.values()) {
            Category category = cosmetic.getSlot() == null ? null : Category.of(cosmetic.getSlot());
            if (category == null) continue;
            ConfigurationNode config = cosmetic.getConfig();
            if (config == null) config = me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader.builder().build().createNode();
            // No rarity = not part of the FearLand catalog (old test cosmetics, upstream examples): hidden from the GUI,
            // never owned or sold; HMCC keeps handling them with their permission.
            if (config.node("rarity").virtual() || config.node("rarity").getString("").isBlank()) continue;
            CatalogEntry entry = CatalogReader.read(cosmetic.getId(), category, config, itemName(cosmetic),
                problem -> log.warning("Catalog: " + problem));
            items.add(new Catalog.Sorted(entry, CatalogReader.order(config)));
        }
        snapshot = new Catalog(items);
        catalog = snapshot;
        return snapshot;
    }

    private static @Nullable String itemName(Cosmetic cosmetic) {
        try {
            ItemStack item = cosmetic.getItem();
            ItemMeta meta = item == null ? null : item.getItemMeta();
            Component name = meta == null ? null : meta.hasDisplayName() ? meta.displayName() : meta.hasItemName() ? meta.itemName() : null;
            return name == null ? null : PlainTextComponentSerializer.plainText().serialize(name);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public @NotNull List<CatalogEntry> catalog(@NotNull Category category) {
        return current().of(category);
    }

    @Override
    public @NotNull Optional<CatalogEntry> entry(@NotNull String cosmeticId) {
        return current().find(cosmeticId);
    }

    @Override
    public boolean enabledHere(@NotNull Category category) {
        return FearlandSettings.get().enabled(category);
    }

    // ---- collection

    @Override
    public @NotNull OwnState state(@NotNull Player player, @NotNull String cosmeticId) {
        Optional<CatalogEntry> entry = entry(cosmeticId);
        if (entry.isEmpty()) return OwnState.LOCKED;
        if (equipped(player, entry.get())) return OwnState.EQUIPPED;
        if (ownership.owns(player.getUniqueId(), entry.get())) return OwnState.OWNED;
        return allAccess(player) ? OwnState.ACCESS : OwnState.LOCKED;
    }

    /** {@code fearland.cosmetics.all}, the exact node: use any catalog cosmetic without owning it (no row, no Cash). */
    private static boolean allAccess(@Nullable Player player) {
        return player != null && player.hasPermission(Permissions.ALL);
    }

    private boolean equipped(Player player, CatalogEntry entry) {
        CosmeticUser user = CosmeticUsers.getUser(player.getUniqueId());
        if (user == null) return false;
        for (CosmeticSlot slot : entry.category().slots()) {
            Cosmetic worn = user.getCosmetic(slot);
            if (worn != null && worn.getId().equals(entry.id())) return true;
        }
        return false;
    }

    @Override
    public int ownedCount(@NotNull Player player, @NotNull Category category) {
        return ownership.count(player.getUniqueId(), catalog(category));
    }

    @Override
    public @NotNull EquipResult toggle(@NotNull Player player, @NotNull String cosmeticId) {
        Optional<CatalogEntry> found = entry(cosmeticId);
        Cosmetic cosmetic = Cosmetics.getCosmetic(cosmeticId);
        CosmeticUser user = CosmeticUsers.getUser(player.getUniqueId());
        if (found.isEmpty() || cosmetic == null || user == null) return EquipResult.UNKNOWN;
        CatalogEntry entry = found.get();
        if (equipped(player, entry)) {
            for (CosmeticSlot slot : entry.category().slots()) {
                Cosmetic worn = user.getCosmetic(slot);
                if (worn != null && worn.getId().equals(entry.id())) user.removeCosmeticSlot(slot);
            }
            if (entry.category() == Category.TAG_ULTRA) syncVipTag(player, null);
            return EquipResult.REMOVED;
        }
        EquipResult refused = refusal(player.getUniqueId(), entry);
        if (refused != null) return refused;
        equip(user, entry, cosmetic);
        return EquipResult.EQUIPPED;
    }

    @Override
    public @NotNull List<CatalogEntry> equippedEntries(@NotNull Player player) {
        List<CatalogEntry> worn = new ArrayList<>();
        for (Category category : Category.values()) {
            // a category turned off after it was worn still shows, so the player can take it off
            for (CatalogEntry entry : catalog(category)) if (equipped(player, entry)) worn.add(entry);
        }
        return worn;
    }

    @Override
    public boolean unequip(@NotNull Player player, @NotNull String cosmeticId) {
        Optional<CatalogEntry> found = entry(cosmeticId);
        CosmeticUser user = CosmeticUsers.getUser(player.getUniqueId());
        if (found.isEmpty() || user == null || !equipped(player, found.get())) return false;
        for (CosmeticSlot slot : found.get().category().slots()) {
            Cosmetic worn = user.getCosmetic(slot);
            if (worn != null && worn.getId().equals(cosmeticId)) user.removeCosmeticSlot(slot);
        }
        if (found.get().category() == Category.TAG_ULTRA) syncVipTag(player, null);
        return true;
    }

    @Override
    public int unequipAll(@NotNull Player player) {
        CosmeticUser user = CosmeticUsers.getUser(player.getUniqueId());
        if (user == null) return 0;
        List<CatalogEntry> equipped = equippedEntries(player);
        int removed = equipped.size();
        for (Category category : Category.values()) clear(user, category);
        if (equipped.stream().anyMatch(entry -> entry.category() == Category.TAG_ULTRA)) syncVipTag(player, null);
        return removed;
    }

    /** Why the player cannot wear the cosmetic right now, or null when they can. */
    private @Nullable EquipResult refusal(UUID player, CatalogEntry entry) {
        RankTags.Rank rank = entry.category() == Category.TAG_ULTRA ? RankTags.rankOf(entry.id()) : null;
        // a rank tag variant is not an Ultra privilege: its rank decides, below
        boolean ultra = entry.category() == Category.TAG_ULTRA && (rank != null || ultra(player));
        Player online = Bukkit.getPlayer(player);
        EquipResult refused = EquipRules.refusal(enabledHere(entry.category()), ownership.owns(player, entry), allAccess(online), entry.category(), ultra);
        if (refused != null || rank == null) return refused;
        return online != null && rankAllowed(online, rank) ? null : EquipResult.REQUIRES_RANK;
    }

    @Override
    public boolean visible(@NotNull Player player, @NotNull CatalogEntry entry) {
        if (entry.category() != Category.TAG_ULTRA) return true;
        RankTags.Rank rank = RankTags.rankOf(entry.id());
        return rank != null ? rankAllowed(player, rank) : ultra(player);
    }

    /** The player holds the rank or one above it in its ladder ({@code tag-ladders}). */
    private boolean rankAllowed(@NotNull Player player, @NotNull RankTags.Rank rank) {
        return RankTags.allowed(group -> hasRankGroup(player, group), FearlandSettings.get().tagLadders()).contains(rank.id());
    }

    /** One per category: the other slots of the category (the three accessory slots) are cleared first. */
    private void equip(CosmeticUser user, CatalogEntry entry, Cosmetic cosmetic) {
        for (CosmeticSlot slot : entry.category().slots()) {
            if (slot != cosmetic.getSlot() && user.hasCosmeticInSlot(slot)) user.removeCosmeticSlot(slot);
        }
        user.addCosmetic(cosmetic);
        user.updateCosmetic(cosmetic.getSlot());
        if (entry.category() == Category.TAG_ULTRA) {
            String tag = cosmetic instanceof FearlandCosmetic fc ? fc.node("tag").getString() : null;
            syncVipTag(user.getPlayer(), tag);
        }
    }

    private void clear(CosmeticUser user, Category category) {
        for (CosmeticSlot slot : category.slots()) if (user.hasCosmeticInSlot(slot)) user.removeCosmeticSlot(slot);
    }

    @Override
    public boolean ultra(@NotNull Player player) {
        return Services.find(VipInfo.class)
                .map(vip -> vip.activeRank(player.getUniqueId()).map("ultra"::equalsIgnoreCase).orElse(false))
                .orElseGet(() -> player.hasPermission(FearlandSettings.get().ultraPermission()));
    }

    private boolean hasRankGroup(@NotNull Player player, @NotNull String group) {
        if (player.hasPermission("group." + group)) return true;
        return Services.find(VipInfo.class).flatMap(vip -> vip.activeRank(player.getUniqueId()))
                .map(active -> vipRankAllows(active, group)).orElse(false);
    }

    private static boolean vipRankAllows(@NotNull String active, @NotNull String required) {
        List<String> ranks = List.of("ultra", "elite", "mvp", "vip");
        int activeIndex = ranks.indexOf(active.toLowerCase(java.util.Locale.ROOT));
        int requiredIndex = ranks.indexOf(required.toLowerCase(java.util.Locale.ROOT));
        return activeIndex >= 0 && requiredIndex >= 0 && activeIndex <= requiredIndex;
    }

    private static void syncVipTag(@NotNull Player player, @Nullable String tag) {
        Services.find(VipInfo.class).ifPresent(vip -> vip.selectTag(player.getUniqueId(), tag)
                .exceptionally(error -> false));
    }

    private boolean ultra(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        return player != null && ultra(player);
    }

    // ---- economy

    @Override
    public long balance(@NotNull Player player) {
        return Math.max(0, economy.balance(player.getUniqueId()));
    }

    @Override
    public @NotNull String currencySymbol() {
        return economy.symbol();
    }

    @Override
    public @NotNull CompletableFuture<PurchaseResult> buy(@NotNull Player player, @NotNull String cosmeticId) {
        Optional<CatalogEntry> entry = entry(cosmeticId);
        if (entry.isEmpty()) return CompletableFuture.completedFuture(PurchaseResult.NOT_FOR_SALE);
        if (entry.get().category() == Category.TAG_ULTRA && !ultra(player)) {
            return CompletableFuture.completedFuture(PurchaseResult.NOT_FOR_SALE);
        }
        boolean inShowcase = showcase(clock.get()).products().contains(cosmeticId);
        return purchases.buy(player.getUniqueId(), entry.get(), inShowcase, purchaseExecutor);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> grant(@NotNull UUID player, @NotNull String cosmeticId) {
        if (entry(cosmeticId).isEmpty()) return CompletableFuture.completedFuture(false);
        CosmeticStore db = store.get();
        if (!db.available()) return CompletableFuture.completedFuture(false);
        return CompletableFuture.supplyAsync(() -> {
            boolean added = db.grant(player, cosmeticId, "staff");
            ownership.addOwned(player, cosmeticId);
            return added;
        }, purchaseExecutor);
    }

    // ---- shop

    /** The effective selection: the schedule combined with the shared admin state (reroll, manual list). */
    @Override
    public @NotNull Showcase showcase(@NotNull Instant now) {
        return admin.showcase(now);
    }

    private @NotNull ShowcaseSchedule scheduleNow() {
        ShowcaseSchedule active = showcaseSchedule;
        if (active == null) {
            try {
                active = schedule.get();
            } catch (RuntimeException e) {
                log.log(Level.SEVERE, "shop.yml is invalid; the showcase is empty", e);
            }
            if (active == null) active = new ShowcaseSchedule(java.time.Duration.ofHours(24), Instant.EPOCH, 0, 0, List.of());
            showcaseSchedule = active;
        }
        return active;
    }

    // ---- presets

    @Override
    public @NotNull List<PresetView> presets(@NotNull Player player) {
        UUID uuid = player.getUniqueId();
        List<PresetView> views = new ArrayList<>();
        for (int slot = 1; slot <= 4; slot++) {
            boolean free = slot <= 2;
            views.add(new PresetView(slot, "Preset " + slot, free, ownership.slotUnlocked(uuid, slot),
                free ? 0 : Math.max(0, FearlandSettings.get().presetPrice(slot)), ownership.preset(uuid, slot)));
        }
        return views;
    }

    @Override
    public @NotNull CompletableFuture<PurchaseResult> unlockPreset(@NotNull Player player, int slot) {
        return purchases.unlockPreset(player.getUniqueId(), slot, FearlandSettings.get().presetPrice(slot), purchaseExecutor);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> savePreset(@NotNull Player player, int slot) {
        UUID uuid = player.getUniqueId();
        if (slot < 1 || slot > 4 || !ownership.slotUnlocked(uuid, slot)) return CompletableFuture.completedFuture(false);
        List<String> worn = new ArrayList<>();
        CosmeticUser user = CosmeticUsers.getUser(uuid);
        if (user != null) {
            for (Category category : Category.values()) {
                for (CosmeticSlot cosmeticSlot : category.slots()) {
                    Cosmetic cosmetic = user.getCosmetic(cosmeticSlot);
                    if (cosmetic != null && entry(cosmetic.getId()).isPresent()) {
                        worn.add(cosmetic.getId());
                        break; // one per category
                    }
                }
            }
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                store.get().savePreset(uuid, slot, worn);
                Ownership.Player data = ownership.get(uuid);
                if (data != null) data.presets.put(slot, List.copyOf(worn));
                return true;
            } catch (RuntimeException e) {
                log.log(Level.WARNING, "Could not save preset " + slot + " of " + uuid + ": " + e.getMessage());
                return false;
            }
        }, executor);
    }

    @Override
    public @NotNull Map<String, String> collections() {
        return FearlandSettings.get().collections();
    }

    @Override
    public @NotNull CompletableFuture<Integer> equipCollection(@NotNull Player player, @NotNull String collection) {
        CompletableFuture<Integer> done = new CompletableFuture<>();
        Runnable apply = () -> {
            try {
                done.complete(equipCollectionNow(player, collection));
            } catch (RuntimeException e) {
                log.log(Level.WARNING, "Could not equip the collection " + collection + " of " + player.getName(), e);
                done.complete(0);
            }
        };
        if (Bukkit.isPrimaryThread()) apply.run();
        else Bukkit.getScheduler().runTask(plugin, apply);
        return done;
    }

    /** Main thread. What is already worn of the collection wins its category. */
    private int equipCollectionNow(Player player, String collection) {
        UUID uuid = player.getUniqueId();
        CosmeticUser user = CosmeticUsers.getUser(uuid);
        if (user == null) return 0;
        List<String> ids = new ArrayList<>();
        for (Category category : Category.values()) {
            for (CatalogEntry entry : catalog(category)) {
                if (!collection.equals(entry.collection())) continue;
                if (equipped(player, entry)) ids.addFirst(entry.id());
                else ids.add(entry.id());
            }
        }
        int equipped = 0;
        for (CatalogEntry entry : PresetPlan.compute(ids, this::entry, entry -> refusal(uuid, entry) == null).values()) {
            Cosmetic cosmetic = Cosmetics.getCosmetic(entry.id());
            if (cosmetic == null) continue;
            if (!equipped(player, entry)) equip(user, entry, cosmetic);
            equipped++;
        }
        sweep(player);
        return equipped;
    }

    @Override
    public @NotNull CompletableFuture<Integer> applyPreset(@NotNull Player player, int slot) {
        CompletableFuture<Integer> done = new CompletableFuture<>();
        Runnable apply = () -> {
            try {
                done.complete(applyNow(player, slot));
            } catch (RuntimeException e) {
                log.log(Level.WARNING, "Could not apply preset " + slot + " of " + player.getName(), e);
                done.complete(0);
            }
        };
        if (Bukkit.isPrimaryThread()) apply.run();
        else Bukkit.getScheduler().runTask(plugin, apply);
        return done;
    }

    /** Main thread: the whole outfit is decided first, then applied in one go. */
    private int applyNow(Player player, int slot) {
        UUID uuid = player.getUniqueId();
        CosmeticUser user = CosmeticUsers.getUser(uuid);
        if (user == null || slot < 1 || slot > 4 || !ownership.slotUnlocked(uuid, slot)) return 0;
        Map<Category, CatalogEntry> plan = PresetPlan.compute(ownership.preset(uuid, slot), this::entry, entry -> refusal(uuid, entry) == null);
        for (Category category : Category.values()) {
            if (!plan.containsKey(category) && enabledHere(category)) clear(user, category);
        }
        int equipped = 0;
        for (CatalogEntry entry : plan.values()) {
            Cosmetic cosmetic = Cosmetics.getCosmetic(entry.id());
            if (cosmetic == null) continue;
            if (equipped(player, entry)) {
                equipped++;
                continue;
            }
            equip(user, entry, cosmetic);
            equipped++;
        }
        sweep(player);
        return equipped;
    }

    // ---- fearland.cosmetics.all

    /** Every online player, main thread: the periodic check that removes what is no longer owned nor covered by {@code .all}. */
    public void sweepAccess() {
        for (UUID uuid : online) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) sweep(player);
        }
    }

    /**
     * Takes off the worn catalog cosmetics that are not truly owned (a row, or origin gratis) once the player has no
     * {@code fearland.cosmetics.all}; owned ones stay. A player whose ownership is not loaded is skipped (see
     * {@link EquipRules#mustRemove}). Main thread.
     */
    void sweep(Player player) {
        UUID uuid = player.getUniqueId();
        CosmeticUser user = CosmeticUsers.getUser(uuid);
        if (user == null) return;
        boolean loaded = ownership.loaded(uuid);
        boolean all = allAccess(player);
        if (!loaded || all) return;
        List<String> removed = new ArrayList<>();
        for (Category category : Category.values()) {
            for (CosmeticSlot slot : category.slots()) {
                Cosmetic worn = user.getCosmetic(slot);
                if (worn == null) continue;
                Optional<CatalogEntry> entry = entry(worn.getId());
                if (entry.isEmpty() || !EquipRules.mustRemove(true, ownership.owns(uuid, entry.get()), false)) continue;
                user.removeCosmeticSlot(slot);
                removed.add(entry.get().name());
            }
        }
        if (!removed.isEmpty()) {
            player.sendMessage(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(
                "<#e22c27>Perdeste o acesso total.</#e22c27> <#cbd1d7>Foi removido: " + String.join(", ",
                    removed.stream().map(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage()::escapeTags).toList()) + "</#cbd1d7>"));
        }
    }

    // ---- ranking

    private void invalidateRanking() {
        synchronized (this) {
            rankingGeneration++;
            rankingRows = null;
            rankingInFlight = null; // a query started before the purchase must not answer the next request
        }
    }

    @Override
    public @NotNull CompletableFuture<Ranking> ranking(@NotNull UUID viewer) {
        return sortedRows().handle((rows, error) -> {
            if (error != null) {
                log.log(Level.WARNING, "Ranking unavailable: " + error.getMessage());
                return new Ranking(List.of(), null, 0, clock.get());
            }
            return RankingBuilder.build(rows, viewer, clock.get());
        });
    }

    private synchronized CompletableFuture<List<RankRow>> sortedRows() {
        List<RankRow> cached = rankingRows;
        if (cached != null && System.currentTimeMillis() - rankingAt < RANKING_TTL_MS) return CompletableFuture.completedFuture(cached);
        if (rankingInFlight != null) return rankingInFlight;
        int generation = rankingGeneration;
        List<String> ids = current().all().stream().map(CatalogEntry::id).toList(); // only cosmetics of today's catalog count
        CompletableFuture<List<RankRow>> future = CompletableFuture.supplyAsync(() -> RankingBuilder.sorted(store.get().totals(ids)), executor);
        rankingInFlight = future;
        future.whenComplete((rows, error) -> {
            synchronized (this) {
                if (rankingInFlight == future) rankingInFlight = null;
                if (error == null && generation == rankingGeneration) {
                    rankingRows = rows;
                    rankingAt = System.currentTimeMillis();
                }
            }
        });
        return future;
    }

    // ---- preview

    @Override
    public boolean preview(@NotNull Player player, @NotNull String cosmeticId) {
        return PreviewService.preview(player, cosmeticId);
    }

    @Override
    public boolean preview(@NotNull Player player, @NotNull String cosmeticId, @Nullable Runnable onFinish) {
        return PreviewService.preview(player, cosmeticId, onFinish);
    }

    @Override
    public @NotNull Optional<Component> chatSample(@NotNull Player player, @NotNull String cosmeticId) {
        Cosmetic cosmetic = Cosmetics.getCosmetic(cosmeticId);
        Category category = cosmetic == null ? null : Category.of(cosmetic.getSlot());
        if (category == null || category.group() != Group.CHAT) return Optional.empty();
        Component sample = ChatPreview.sample(player, category, cosmetic);
        return sample.equals(Component.empty()) ? Optional.empty() : Optional.of(sample);
    }

    // ---- OwnershipGate

    @Override
    public @Nullable Boolean check(@NotNull UUID player, @NotNull Cosmetic cosmetic) {
        Optional<CatalogEntry> entry = entry(cosmetic.getId());
        if (entry.isEmpty()) return null; // outside the catalog: HMCC's permission check
        return refusal(player, entry.get()) == null; // fails closed: an unloaded player owns only the free cosmetics
    }

    @Override
    public @NotNull List<CosmeticSlot> rivals(@NotNull Cosmetic cosmetic) {
        Optional<CatalogEntry> entry = entry(cosmetic.getId());
        if (entry.isEmpty() || cosmetic.getSlot() == null) return List.of();
        return EquipRules.rivals(entry.get().category(), cosmetic.getSlot());
    }

    @Override
    public @NotNull CompletableFuture<Void> prepare(@NotNull Player player) {
        online.add(player.getUniqueId());
        return load(player, 1);
    }

    /** After the store comes up late (migration retry): the online players without ownership are loaded now. Main thread. */
    public void reloadOnline() {
        for (UUID uuid : online) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && !ownership.loaded(uuid)) load(player, 1);
        }
    }

    private static final int LOAD_ATTEMPTS = 3;
    private static final long LOAD_RETRY_TICKS = 20L * 10;

    /** Main thread. A failure is logged and tried again (a few times); until it works the player owns only free cosmetics. */
    private CompletableFuture<Void> load(Player player, int attempt) {
        UUID uuid = player.getUniqueId();
        CosmeticStore db = store.get();
        String name = player.getName();
        if (!db.available()) {
            log.warning("Cosmetics of " + name + " not loaded: the store is off. They own only free cosmetics until it comes back (the player is loaded when it does).");
            return CompletableFuture.completedFuture(null);
        }
        List<String> legacy = legacy(player);
        return CompletableFuture.runAsync(() -> {
            db.touch(uuid, name);
            Set<String> owned = new HashSet<>(db.owned(uuid));
            List<String> missing = new ArrayList<>();
            for (String id : legacy) if (!owned.contains(id)) missing.add(id);
            if (!missing.isEmpty()) {
                db.grantAll(uuid, missing, "legacy");
                owned.addAll(missing);
            }
            Map<Integer, List<String>> presets = new HashMap<>(db.presets(uuid));
            Set<Integer> slots = db.unlockedSlots(uuid);
            ownership.put(uuid, new Ownership.Player(owned, presets, slots));
            db.settings(uuid).ifPresent(prefs -> ViewerPrefs.set(uuid, prefs));
            if (!online.contains(uuid)) { // left while the load was running
                ownership.forget(uuid);
                ViewerPrefs.forget(uuid);
            }
        }, executor).thenRun(() -> {
            try {
                // loaded: anything worn that is neither owned nor covered by .all comes off (stored equipment, lost permission)
                Bukkit.getScheduler().runTask(plugin, () -> {
                    Player current = Bukkit.getPlayer(uuid);
                    if (current != null && online.contains(uuid)) sweep(current);
                });
            } catch (RuntimeException e) { // plugin disabling
                log.warning("Access check of " + name + " not scheduled: " + e.getMessage());
            }
        }).exceptionally(error -> {
            boolean again = attempt < LOAD_ATTEMPTS;
            log.log(Level.WARNING, "Could not load the cosmetics of " + name + " (attempt " + attempt + "/" + LOAD_ATTEMPTS
                + "; until it works the player owns only free cosmetics" + (again ? ", retrying" : ", giving up") + "): " + error.getMessage());
            if (again) {
                try {
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        Player current = Bukkit.getPlayer(uuid);
                        if (current != null && online.contains(uuid) && !ownership.loaded(uuid)) load(current, attempt + 1);
                    }, LOAD_RETRY_TICKS);
                } catch (RuntimeException e) { // plugin disabling
                    log.warning("Retry of the cosmetics load of " + name + " not scheduled: " + e.getMessage());
                }
            }
            return null;
        });
    }

    /**
     * The catalog cosmetics whose old permission node(s) are set explicitly on the player (LuckPerms, exact keys): they
     * own them from now on. Wildcards and ops never import (they would own the whole catalog for ever); without
     * LuckPerms nothing is imported. Main thread.
     */
    private List<String> legacy(Player player) {
        if (player.isOp()) return List.of();
        Set<String> nodes = Bukkit.getPluginManager().isPluginEnabled("LuckPerms") ? LuckPermsNodes.explicit(player.getUniqueId()) : null;
        if (nodes == null) {
            if (legacyWarned.compareAndSet(false, true)) {
                log.warning("Legacy permission import is skipped: LuckPerms is not available (or has not loaded the player). Only exact nodes set on a player are imported, never a resolved permission check.");
            }
            return List.of();
        }
        List<LegacyImport.Requirement> required = new ArrayList<>();
        for (Cosmetic cosmetic : Cosmetics.values()) {
            if (!cosmetic.requiresPermission() || entry(cosmetic.getId()).isEmpty()) continue;
            String category = cosmetic.requiresCategoryPermission() ? cosmetic.getCategoryPermission() : null;
            required.add(new LegacyImport.Requirement(cosmetic.getId(), category, cosmetic.getPermission()));
        }
        return LegacyImport.select(required, nodes);
    }
}
