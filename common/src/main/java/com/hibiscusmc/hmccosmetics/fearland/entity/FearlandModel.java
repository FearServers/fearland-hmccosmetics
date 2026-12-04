package com.hibiscusmc.hmccosmetics.fearland.entity;

import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.animation.property.IAnimationProperty;
import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.model.ModeledEntity;
import com.ticxo.modelengine.api.model.bone.BoneBehaviorTypes;
import com.ticxo.modelengine.api.model.bone.type.PlayerLimb;
import org.bukkit.entity.Player;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The only class of the cosmetics that touches ModelEngine (loaded only when ModelEngine is enabled and a model
 * cosmetic is summoned), shared by mounts and pets. A model sits on an invisible base entity that the caller moves.
 * Compiled against R4.0.6; the server runs R4.2.0. Animation names are the ones after the last dot in the blueprint
 * and must not be ModelEngine's default state names (idle, walk, jump...), which it would also play by itself.
 */
public final class FearlandModel {

    private static final double LERP = 0.12;

    private final Entity base;
    private final ModeledEntity modeled;
    private final ActiveModel model;
    private @Nullable String playing;
    private @Nullable IAnimationProperty property;

    public static boolean exists(@NotNull String blueprint) {
        return ModelEngineAPI.getBlueprint(blueprint) != null;
    }

    public FearlandModel(@NotNull Entity base, @NotNull String blueprint, double scale) {
        this.base = base;
        this.modeled = ModelEngineAPI.getOrCreateModeledEntity(base);
        this.model = ModelEngineAPI.createActiveModel(ModelEngineAPI.getBlueprint(blueprint));
        model.setCanHurt(false);
        model.setScale(scale);
        modeled.addModel(model, false);
        modeled.setBaseEntityVisible(false);
    }

    /**
     * Draws {@code player}'s skin on the blueprint's player-limb bones (tags phead, pbody, prarm, plarm, prleg, plleg):
     * the rider is part of the model, posed and animated with it. Limb bones without a skin render nothing, so a pet
     * made from the same blueprint shows no rider. Returns how many limbs were skinned (0 = the blueprint has none, or the
     * player has no skin URL, as in offline mode, and must stay visible).
     */
    public int skinRider(@NotNull Player player) {
        // without a skin URL (offline mode) ModelEngine cannot draw the limbs: keep the real player visible instead
        if (player.getPlayerProfile().getTextures().getSkin() == null) return 0;
        int skinned = 0;
        for (var bone : model.getBones().values()) {
            var limb = bone.getBoneBehavior(BoneBehaviorTypes.PLAYER_LIMB);
            if (limb.isPresent()) {
                limb.get().setTexture(player);
                skinned++;
            }
        }
        return skinned;
    }

    /** Plays {@code animation} (no-op when null or already playing) blending from the previous one. */
    public void play(@Nullable String animation) {
        if (animation == null || animation.equals(playing)) return;
        var handler = model.getAnimationHandler();
        if (playing != null) handler.stopAnimation(playing);
        property = handler.playAnimation(animation, LERP, LERP, 1.0, true);
        playing = animation;
    }

    public @Nullable String playing() {
        return playing;
    }

    /** Playback speed of the current animation (1 = as authored). */
    public void speed(double speed) {
        if (property != null) property.setSpeed(speed);
    }

    /** Position of the current animation in [0, 1), 0 when none. */
    public double phase() {
        if (property == null) return 0;
        double length = property.getBlueprintAnimation().getLength();
        return length <= 0 ? 0 : (property.getTime() % length) / length;
    }

    public void destroy() {
        modeled.destroy();
        ModelEngineAPI.removeModeledEntity(base);
    }
}
