package com.hibiscusmc.hmccosmetics.fearland.gui;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** What the clicks of the dialog do; each one ends by redrawing from the backend. */
public interface Actions {

    /** Draws {@code state} with fresh data (fetching the ranking first when the Top needs it). */
    void open(@NotNull Player player, @NotNull GuiState state);

    /** Equips a cosmetic (does nothing when it is already worn: removing is {@link #unequip}). */
    void equip(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId);

    /** Removes one worn cosmetic and nothing else: never equips, idempotent (a stale click does nothing). */
    void unequip(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId);

    /** The click of "Confirmar" on {@code state.confirm()}: re-checks, then buys, unlocks or overwrites. */
    void confirm(@NotNull Player player, @NotNull GuiState state);

    /** Starts the NPC preview (closing the dialog) or reports it is unavailable. */
    void preview(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId);

    void savePreset(@NotNull Player player, @NotNull GuiState state, int slot);

    void applyPreset(@NotNull Player player, @NotNull GuiState state, int slot);

    /** Equips what the player may use of a collection. */
    default void equipCollection(@NotNull Player player, @NotNull GuiState state, @NotNull String collection) {}

    /** Does nothing; for layout tests. */
    Actions NONE = new Actions() {
        @Override
        public void open(@NotNull Player player, @NotNull GuiState state) {}

        @Override
        public void equip(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId) {}

        @Override
        public void unequip(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId) {}

        @Override
        public void confirm(@NotNull Player player, @NotNull GuiState state) {}

        @Override
        public void preview(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId) {}

        @Override
        public void savePreset(@NotNull Player player, @NotNull GuiState state, int slot) {}

        @Override
        public void applyPreset(@NotNull Player player, @NotNull GuiState state, int slot) {}
    };
}
