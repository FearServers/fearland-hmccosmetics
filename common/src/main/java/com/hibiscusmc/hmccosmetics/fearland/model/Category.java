package com.hibiscusmc.hmccosmetics.fearland.model;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The categories of FearLand Cosmetics, in display order, with their group and the HMCC slots they hold.
 * At most one cosmetic per category is equipped.
 * {@link #settingsKey} is the key in {@code fearland.yml > categories} that turns the category on or off per server.
 */
public enum Category {
    CHAPEU(Group.VISUAL, "chapeu", "Chapéu", CosmeticSlot.HELMET),
    MOCHILA(Group.VISUAL, "mochila", "Mochila", CosmeticSlot.BACKPACK),
    MAO(Group.VISUAL, "mao", "Na mão", CosmeticSlot.OFFHAND),
    BALOES(Group.VISUAL, "baloes", "Balões", CosmeticSlot.BALLOON),
    PLANADORES(Group.VISUAL, "planadores", "Planadores", CosmeticSlot.GLIDER),
    AURAS(Group.PARTICULAS, "auras", "Auras", CosmeticSlot.AURA),
    RASTROS(Group.PARTICULAS, "rastros", "Rastros", CosmeticSlot.TRAIL),
    SALTOS(Group.PARTICULAS, "saltos", "Efeitos de salto", CosmeticSlot.JUMP),
    CORES_CHAT(Group.CHAT, "cores-chat", "Cores do chat", CosmeticSlot.CHAT_COLOR),
    ENTRADA(Group.CHAT, "entrada", "Mensagens de entrada", CosmeticSlot.JOIN_MESSAGE),
    SAIDA(Group.CHAT, "saida", "Mensagens de saída", CosmeticSlot.QUIT_MESSAGE),
    TAG_ULTRA(Group.CHAT, "tag-ultra", "Tags", CosmeticSlot.ULTRA_TAG),
    KILL(Group.COMBATE, "kill", "Efeitos de kill", CosmeticSlot.KILL_EFFECT),
    MORTE(Group.COMBATE, "morte", "Efeitos de morte", CosmeticSlot.DEATH_EFFECT),
    VITORIA(Group.COMBATE, "vitoria", "Efeitos de vitória", CosmeticSlot.VICTORY_EFFECT);

    private final Group group;
    private final String id;
    private final String title;
    private final List<CosmeticSlot> slots;

    Category(Group group, String id, String title, CosmeticSlot... slots) {
        this.group = group;
        this.id = id;
        this.title = title;
        this.slots = List.of(slots);
    }

    public @NotNull Group group() {
        return group;
    }

    public @NotNull String id() {
        return id;
    }

    /** Hat, backpack and hand keep the one switch they had as Acessórios. */
    public @NotNull String settingsKey() {
        return this == CHAPEU || this == MOCHILA || this == MAO ? "acessorios" : id;
    }

    public @NotNull String title() {
        return title;
    }

    public @NotNull List<CosmeticSlot> slots() {
        return slots;
    }

    /** Listed under "Extras" in "Meu visual" (CMN-04); only these can be capsules. */
    public boolean extra() {
        return switch (this) {
            case MAO, PLANADORES, AURAS, RASTROS, SALTOS, MORTE, ENTRADA, SAIDA -> true;
            default -> false;
        };
    }

    public static @NotNull List<Category> of(@NotNull Group group) {
        return java.util.Arrays.stream(values()).filter(c -> c.group == group).toList();
    }

    public static @Nullable Category of(@NotNull CosmeticSlot slot) {
        for (Category category : values()) if (category.slots.contains(slot)) return category;
        return null;
    }

    public static @Nullable Category byId(@NotNull String id) {
        for (Category category : values()) if (category.id.equalsIgnoreCase(id)) return category;
        return null;
    }
}
