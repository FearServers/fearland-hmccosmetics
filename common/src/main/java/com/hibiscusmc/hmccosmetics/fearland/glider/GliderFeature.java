package com.hibiscusmc.hmccosmetics.fearland.glider;

import br.fearland.core.Services;
import br.fearland.cosmetics.api.WornGlider;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import com.hibiscusmc.hmccosmetics.user.CosmeticUsers;
import java.util.Optional;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Publishes {@link WornGlider}: the «Planadores» cosmetic a player wears, for the plugin that owns the flight (the
 * Battle Pit descent) to show. Equipping, ownership and persistence stay with HMCCosmetics; this only reads the slot.
 * Catalog keys: {@code glider.scale} (default 1.0) and {@code glider.offset-y} (default 0.6).
 */
public final class GliderFeature implements FearlandFeature, WornGlider {

    private boolean registered;

    @Override
    public void start(@NotNull Plugin plugin) {
        Services.register(WornGlider.class, this);
        registered = true;
    }

    @Override
    public void stop() {
        if (registered) Services.unregister(WornGlider.class);
        registered = false;
    }

    @Override
    public @NotNull Optional<Glider> worn(@NotNull Player player) {
        if (!FearlandSettings.get().enabled(Category.PLANADORES)) return Optional.empty();
        CosmeticUser user = CosmeticUsers.getUser(player);
        if (user == null || user.isHidden(CosmeticUser.HiddenReason.VANISH)) return Optional.empty();
        Cosmetic cosmetic = user.getCosmetic(CosmeticSlot.GLIDER);
        if (!(cosmetic instanceof FearlandCosmetic glider)) return Optional.empty();
        ItemStack item = glider.getItem();
        if (item == null || item.isEmpty()) return Optional.empty();
        return Optional.of(new Glider(glider.getId(), item.clone(), (float) glider.node("glider", "scale").getDouble(1.0),
                glider.node("glider", "offset-y").getDouble(0.6)));
    }
}
