package com.hibiscusmc.hmccosmetics.fearland.skin;

import br.fearland.paper.dialog.PlayerSkins;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore.SavedPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * The loader behind the dialog's {@link PlayerSkins} (which keeps one result per player). The network is offline-mode
 * behind Velocity, so Paper's {@code PlayerProfile.update()} never reaches Mojang; a skin is found, in this order:
 * <ol>
 *   <li>the profile of a player online on this server (what SkinsRestorer applied on the proxy);</li>
 *   <li>the texture saved when the player last joined or left a server with this plugin (custom skins of the network);</li>
 *   <li>Mojang by UUID (premium accounts, version 4);</li>
 *   <li>Mojang by name: an offline UUID wears the skin of the premium account of its name, as SkinsRestorer does.</li>
 * </ol>
 * Everything that blocks runs on two threads with a bounded queue; Mojang lookups have a budget per minute; decoded
 * skins are shared by texture URL.
 */
public final class NetworkSkins implements Function<UUID, CompletableFuture<PlayerSkins.Skin>> {

    static final int LOOKUPS_PER_MINUTE = 60;
    static final int MAX_CACHED = 256;
    static final long UNKNOWN_MILLIS = 600_000L;
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    /** A skin on the texture server. */
    public record Texture(@NotNull String url, boolean slim) {}

    /** What the loader needs from the server and from Mojang. {@link #online} runs on the caller, the rest may block. */
    interface Source {
        @NotNull Optional<Texture> online(@NotNull UUID player);

        @NotNull Optional<SavedPlayer> saved(@NotNull UUID player);

        @NotNull Optional<Texture> mojang(@NotNull UUID account);

        @NotNull Optional<UUID> account(@NotNull String name);

        PlayerSkins.@NotNull Skin download(@NotNull Texture texture);
    }

    private final Source source;
    private final Executor executor;
    private final LongSupplier clock;
    private final Map<Texture, CompletableFuture<PlayerSkins.Skin>> textures = lru();
    /** Players Mojang knows nothing about, and until when they are not asked again. */
    private final Map<UUID, Long> unknown = lru();
    private long minuteStart;
    private int lookups;

    NetworkSkins(@NotNull Source source, @NotNull Executor executor, @NotNull LongSupplier clock) {
        this.source = source;
        this.executor = executor;
        this.clock = clock;
    }

    /** The loader of a running server; {@code saved} reads the store (it blocks: it is called off the main thread). */
    public static @NotNull NetworkSkins server(@NotNull Function<UUID, Optional<SavedPlayer>> saved) {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 2, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(64), run -> {
            Thread thread = new Thread(run, "FearLand-Cosmetics-skins");
            thread.setDaemon(true);
            return thread;
        });
        pool.allowCoreThreadTimeOut(true);
        return new NetworkSkins(new ServerSource(saved), pool, System::currentTimeMillis);
    }

    /** Never blocks. A future that fails means no skin now: the page keeps the neutral head. */
    @Override
    public @NotNull CompletableFuture<PlayerSkins.Skin> apply(@NotNull UUID player) {
        Optional<Texture> own = source.online(player);
        if (own.isPresent()) return texture(own.get()).exceptionallyCompose(failure -> offline(player));
        return offline(player);
    }

    private CompletableFuture<PlayerSkins.Skin> offline(UUID player) {
        return async(() -> saved(player)).thenCompose(saved -> {
            Texture kept = saved.map(s -> s.url() == null ? null : new Texture(s.url(), s.slim())).orElse(null);
            String name = saved.map(SavedPlayer::name).orElse(null);
            if (kept == null) return lookup(player, name);
            return texture(kept).exceptionallyCompose(failure -> lookup(player, name));
        });
    }

    /** A store that is off or failing must not stop the Mojang lookups. */
    private Optional<SavedPlayer> saved(UUID player) {
        try {
            return source.saved(player);
        } catch (RuntimeException failure) {
            return Optional.empty();
        }
    }

    private CompletableFuture<PlayerSkins.Skin> lookup(UUID player, @Nullable String name) {
        return async(() -> mojang(player, name)).thenCompose(this::texture);
    }

    private Texture mojang(UUID player, @Nullable String name) {
        synchronized (unknown) {
            Long until = unknown.get(player);
            if (until != null && clock.getAsLong() < until) throw new IllegalStateException("no skin known for " + player);
        }
        Optional<Texture> found = Optional.empty();
        if (player.version() == 4) { // offline UUIDs (version 3) do not exist at Mojang
            spend();
            found = source.mojang(player);
        }
        if (found.isEmpty() && name != null && NAME.matcher(name).matches()) {
            spend();
            Optional<UUID> account = source.account(name);
            if (account.isPresent() && !account.get().equals(player)) {
                spend();
                found = source.mojang(account.get());
            }
        }
        if (found.isEmpty()) {
            // without a name the answer is not final: the store may have it in a moment
            if (name != null) {
                synchronized (unknown) {
                    unknown.put(player, clock.getAsLong() + UNKNOWN_MILLIS);
                }
            }
            throw new IllegalStateException("no skin known for " + player);
        }
        return found.get();
    }

    private synchronized void spend() {
        long now = clock.getAsLong();
        if (now - minuteStart >= 60_000L) {
            minuteStart = now;
            lookups = 0;
        }
        if (++lookups > LOOKUPS_PER_MINUTE) throw new IllegalStateException("skin lookup budget of this minute is spent");
    }

    private CompletableFuture<PlayerSkins.Skin> texture(Texture texture) {
        synchronized (textures) {
            CompletableFuture<PlayerSkins.Skin> known = textures.get(texture);
            if (known != null && !known.isCompletedExceptionally()) return known;
            CompletableFuture<PlayerSkins.Skin> load = async(() -> source.download(texture));
            textures.put(texture, load);
            return load;
        }
    }

    private <T> CompletableFuture<T> async(Supplier<T> work) {
        try {
            return CompletableFuture.supplyAsync(work, executor);
        } catch (RejectedExecutionException full) {
            return CompletableFuture.failedFuture(full);
        }
    }

    private static <K, V> Map<K, V> lru() {
        return new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > MAX_CACHED;
            }
        };
    }
}
