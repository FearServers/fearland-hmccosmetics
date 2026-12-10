package com.hibiscusmc.hmccosmetics.fearland.gui;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** What the clicks of the dialog do; each one ends by redrawing from the backend. */
public interface Actions {

    /** Draws {@code state} with fresh data (fetching the ranking first when the Top needs it). */
    void open(@NotNull Player player, @NotNull GuiState state);

    /** Equips or removes a cosmetic. */
    void toggle(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId);

    /** The click of "Confirmar" on {@code state.confirm()}: re-checks, then buys, unlocks or overwrites. */
    void confirm(@NotNull Player player, @NotNull GuiState state);

    /** Starts the NPC preview (closing the dialog) or reports it is unavailable. */
    void preview(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId);

    /** Immediate buy and unlock: used only by the pages of the old layout until the new ones (which ask first) replace them. */
    void buy(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId);

    void unlockPreset(@NotNull Player player, @NotNull GuiState state, int slot);

    void savePreset(@NotNull Player player, @NotNull GuiState state, int slot);

    void applyPreset(@NotNull Player player, @NotNull GuiState state, int slot);

    /** Does nothing; for layout tests. */
    Actions NONE = new Actions() {
        @Override
        public void open(@NotNull Player player, @NotNull GuiState state) {}

        @Override
        public void toggle(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId) {}

        @Override
        public void buy(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId) {}

        @Override
        public void unlockPreset(@NotNull Player player, @NotNull GuiState state, int slot) {}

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
