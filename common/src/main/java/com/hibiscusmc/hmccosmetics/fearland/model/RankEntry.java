package com.hibiscusmc.hmccosmetics.fearland.model;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** One line of the ranking: unique unlocked cosmetics of a player (online or offline). */
public record RankEntry(int rank, @NotNull UUID player, @NotNull String name, int total) {}
