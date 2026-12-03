package com.hibiscusmc.hmccosmetics.fearland;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The thirteen categories of the cosmetics dialog, in display order, and the slots each groups.
 * {@code id} is the key in {@code fearland.yml > categories} that turns the category on or off per server.
 */
public enum Category {
    ACESSORIOS("acessorios", "Acessórios", CosmeticSlot.HELMET, CosmeticSlot.BACKPACK, CosmeticSlot.OFFHAND),
    AURAS("auras", "Auras", CosmeticSlot.AURA),
    RASTROS("rastros", "Rastros e movimento", CosmeticSlot.TRAIL, CosmeticSlot.JUMP),
    EMOTES("emotes", "Emotes", CosmeticSlot.EMOTE),
    MENSAGENS("mensagens", "Mensagens de entrada", CosmeticSlot.JOIN_MESSAGE),
    COMBATE("combate", "Combate", CosmeticSlot.KILL_EFFECT, CosmeticSlot.DEATH_EFFECT, CosmeticSlot.KILL_SOUND),
    ESPECIAIS("especiais", "Efeitos especiais", CosmeticSlot.TELEPORT_EFFECT, CosmeticSlot.RESPAWN_EFFECT, CosmeticSlot.VICTORY_EFFECT),
    PETS("pets", "Pets", CosmeticSlot.PET),
    BALOES("baloes", "Balões", CosmeticSlot.BALLOON),
    PASSOS("passos", "Sons de passos", CosmeticSlot.STEP_SOUND),
    SPRAYS("sprays", "Sprays", CosmeticSlot.SPRAY),
    EMOJIS("emojis", "Emojis", CosmeticSlot.EMOJI),
    MONTARIAS("montarias", "Montarias", CosmeticSlot.MOUNT);

    private final String id;
    private final String title;
    private final List<CosmeticSlot> slots;

    Category(String id, String title, CosmeticSlot... slots) {
        this.id = id;
        this.title = title;
        this.slots = List.of(slots);
    }

    public @NotNull String id() {
        return id;
    }

    /** Default title; the dialog may override it from its own configuration. */
    public @NotNull String title() {
        return title;
    }

    public @NotNull List<CosmeticSlot> slots() {
        return slots;
    }

    public static @Nullable Category of(@NotNull CosmeticSlot slot) {
        for (Category category : values()) {
            if (category.slots.contains(slot)) return category;
        }
        return null;
    }

    public static @Nullable Category byId(@NotNull String id) {
        for (Category category : values()) {
            if (category.id.equalsIgnoreCase(id)) return category;
        }
        return null;
    }
}
