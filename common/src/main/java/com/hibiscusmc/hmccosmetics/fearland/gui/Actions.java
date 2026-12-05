package com.hibiscusmc.hmccosmetics.fearland.gui;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** What the clicks of the dialog do; each one ends by redrawing from the backend. */
public interface Actions {

    /** Draws {@code state} with fresh data (fetching the ranking first when the Top needs it). */
    void open(@NotNull Player player, @NotNull GuiState state);

    /** Equips or removes a cosmetic. */
    void toggle(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId);

    void buy(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId);

    /** Starts the NPC preview (closing the dialog) or reports it is unavailable. */
    void preview(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId);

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
        public void preview(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId) {}

        @Override
        public void unlockPreset(@NotNull Player player, @NotNull GuiState state, int slot) {}

        @Override
        public void savePreset(@NotNull Player player, @NotNull GuiState state, int slot) {}

        @Override
        public void applyPreset(@NotNull Player player, @NotNull GuiState state, int slot) {}
    };
}
