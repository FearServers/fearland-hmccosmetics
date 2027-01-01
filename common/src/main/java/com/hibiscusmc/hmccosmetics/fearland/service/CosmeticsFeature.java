package com.hibiscusmc.hmccosmetics.fearland.service;

import br.fearland.core.Services;
import br.fearland.cosmetics.api.CosmeticGrants;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetics;
import com.hibiscusmc.hmccosmetics.database.Database;
import com.hibiscusmc.hmccosmetics.database.types.PostgreSQLData;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.chat.ChatPlaceholders;
import com.hibiscusmc.hmccosmetics.fearland.economy.EconomyGateways;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore;
import com.hibiscusmc.hmccosmetics.fearland.store.JdbcCosmeticStore;
import com.hibiscusmc.hmccosmetics.fearland.store.NoStore;
import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;

/**
 * Wires FearLand Cosmetics: the PostgreSQL store (on the pool HMCC already has), the economy, the {@link CosmeticsService}
 * the GUI uses ({@code CosmeticsService.Holder}), the ownership gate HMCC's permission check goes through, the Vitrine
 * ({@code shop.yml}) and the chat placeholders. Without PostgreSQL the store stays off with a clear warning and the
 * plugin keeps working on the old permissions.
 */
public final class CosmeticsFeature implements FearlandFeature, Listener {

    private static final long MIGRATION_RETRY_TICKS = 20L * 30;
    private static final long SWEEP_TICKS = 20L * 30;
    private static final long ADMIN_POLL_TICKS = 20L * 5;

    private final AtomicReference<CosmeticStore> store = new AtomicReference<>(new NoStore("not started"));
    private Plugin plugin;
    private ExecutorService executor;
    private ExecutorService purchaseExecutor;
    private CosmeticsServiceImpl service;
    private BukkitTask retry;
    private BukkitTask sweep;
    private BukkitTask adminPoll;
    private ChatPlaceholders placeholders;
    private com.hibiscusmc.hmccosmetics.fearland.skin.SkinRecorder skinRecorder;
    private static volatile java.util.function.Supplier<CosmeticStore> skinStore;

    /** The name and last texture of a player, for the dialog's heads. Blocks on JDBC; empty while the store is off. */
    public static @NotNull java.util.Optional<CosmeticStore.SavedPlayer> savedPlayer(@NotNull java.util.UUID player) {
        var current = skinStore;
        CosmeticStore db = current == null ? null : current.get();
        return db == null || !db.available() ? java.util.Optional.empty() : db.savedPlayer(player);
    }

    @Override
    public void start(@NotNull Plugin owner) {
        plugin = owner;
        executor = Executors.newFixedThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable, "FearLand-Cosmetics-store");
            thread.setDaemon(true);
            return thread;
        });
        // purchases have their own thread: a slow economy call must not wait behind (or hold up) the ranking and ownership loads
        purchaseExecutor = Executors.newFixedThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable, "FearLand-Cosmetics-purchases");
            thread.setDaemon(true);
            return thread;
        });
        connectStore();
        service = new CosmeticsServiceImpl(owner, store::get,
            EconomyGateways.fearland(() -> FearlandSettings.get().currency(), owner.getLogger()), executor, purchaseExecutor, Instant::now);
        service.shop(this::loadShop);
        OwnershipGate.set(service);
        CosmeticsService.Holder.set(service);
        CosmeticsServiceImpl catalog = service;
        Services.register(CosmeticGrants.class, new Grants(catalog::entry, store::get, catalog.ownership(), purchaseExecutor,
            CosmeticsFeature::item));
        Bukkit.getPluginManager().registerEvents(this, owner);
        skinStore = store::get;
        skinRecorder = new com.hibiscusmc.hmccosmetics.fearland.skin.SkinRecorder(store::get, executor, owner.getLogger());
        Bukkit.getPluginManager().registerEvents(skinRecorder, owner);
        // fearland.cosmetics.all lost: worn cosmetics that are not owned come off (main thread, cheap checks)
        sweep = Bukkit.getScheduler().runTaskTimer(owner, service::sweepAccess, SWEEP_TICKS, SWEEP_TICKS);
        // the shared Vitrine admin row: read at start and every few seconds, off the main thread
        adminPoll = Bukkit.getScheduler().runTaskTimerAsynchronously(owner, service.admin()::refresh, 1L, ADMIN_POLL_TICKS);
        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            placeholders = new ChatPlaceholders();
            placeholders.register();
        }
    }

    private void connectStore() {
        if (!(Database.getData() instanceof PostgreSQLData postgres)) {
            String type = Database.getData() == null ? "unknown" : Database.getData().getClass().getSimpleName();
            plugin.getLogger().warning("FearLand Cosmetics store is OFF: database-settings.type is not postgresql (" + type
                + "). There is no ownership, no purchases, no presets and no ranking; equipment keeps using the old permissions.");
            store.set(new NoStore("database-settings.type is not postgresql"));
            return;
        }
        if (postgres.fearlandDataSource() != null) {
            store.set(new JdbcCosmeticStore(postgres.fearlandDataSource()));
            return;
        }
        store.set(new NoStore("the FearLand tables are not created yet"));
        plugin.getLogger().warning("FearLand Cosmetics store is OFF until its tables can be created; retrying every 30 seconds.");
        retry = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            if (postgres.migrateFearland()) {
                store.set(new JdbcCosmeticStore(postgres.fearlandDataSource()));
                plugin.getLogger().info("FearLand Cosmetics store is ON.");
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (service != null) service.reloadOnline(); // players who joined while it was off get their ownership now
                });
                if (retry != null) retry.cancel();
            }
        }, MIGRATION_RETRY_TICKS, MIGRATION_RETRY_TICKS);
    }

    /** {@code shop.yml}: copied from the jar on first start, then read; the pool keeps only sellable catalog cosmetics. */
    private ShowcaseSchedule loadShop() {
        File file = new File(plugin.getDataFolder(), "shop.yml");
        try {
            if (!file.exists()) {
                try (InputStream defaults = plugin.getResource("shop.yml")) {
                    if (defaults == null) throw new IOException("shop.yml missing from the jar");
                    Files.createDirectories(file.getParentFile().toPath());
                    Files.copy(defaults, file.toPath());
                }
            }
            var root = YamlConfigurationLoader.builder().path(file.toPath()).build().load();
            return ShopConfig.read(root, id -> service.entry(id).map(CatalogEntry::showcased).orElse(false));
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "shop.yml could not be read; the showcase is empty", e);
            return new ShowcaseSchedule(java.time.Duration.ofHours(24), Instant.EPOCH, 0, 0, java.util.List.of());
        }
    }

    private static ItemStack item(String cosmeticId) {
        Cosmetic cosmetic = Cosmetics.getCosmetic(cosmeticId);
        ItemStack item = cosmetic == null ? null : cosmetic.getItem();
        return item == null ? new ItemStack(Material.PAPER) : item.clone();
    }

    @Override
    public void reload() {
        if (service != null) service.reload();
    }

    @Override
    public void stop() {
        HandlerList.unregisterAll(this);
        if (skinRecorder != null) HandlerList.unregisterAll(skinRecorder);
        skinStore = null;
        if (retry != null) retry.cancel();
        retry = null;
        if (sweep != null) sweep.cancel();
        sweep = null;
        if (adminPoll != null) adminPoll.cancel();
        adminPoll = null;
        if (placeholders != null) {
            try {
                placeholders.unregister();
            } catch (RuntimeException ignored) {
                // PlaceholderAPI is already shutting down
            }
            placeholders = null;
        }
        Services.unregister(CosmeticGrants.class);
        CosmeticsService.Holder.set(null);
        OwnershipGate.set(null);
        if (purchaseExecutor != null) {
            // a purchase in flight finishes (charge, grant or refund) before the store and the ownership go away
            purchaseExecutor.shutdown();
            try {
                if (!purchaseExecutor.awaitTermination(15, TimeUnit.SECONDS)) {
                    plugin.getLogger().severe("Cosmetic purchases still running after 15 seconds at shutdown; check the economy history of the references logged above.");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (service != null) service.shutdown();
        if (executor != null) {
            executor.shutdown();
            try {
                executor.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        if (service != null) service.quit(event.getPlayer().getUniqueId());
    }
}
