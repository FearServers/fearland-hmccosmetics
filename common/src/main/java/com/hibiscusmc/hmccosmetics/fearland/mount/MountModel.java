package com.hibiscusmc.hmccosmetics.fearland.mount;

import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.model.ModeledEntity;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The only class of the mounts that touches ModelEngine, so the plugin works without it (it is only loaded when
 * ModelEngine is enabled and a MODEL mount is summoned). Compiled against R4.0.6; the server runs R4.2.0.
 */
final class MountModel {

    private final Entity base;
    private final ModeledEntity modeled;
    private final ActiveModel model;
    private @Nullable String playing;

    static boolean exists(@NotNull String blueprint) {
        return ModelEngineAPI.getBlueprint(blueprint) != null;
    }

    MountModel(@NotNull Entity base, @NotNull String blueprint, double scale) {
        this.base = base;
        this.modeled = ModelEngineAPI.getOrCreateModeledEntity(base);
        this.model = ModelEngineAPI.createActiveModel(ModelEngineAPI.getBlueprint(blueprint));
        model.setCanHurt(false);
        model.setScale(scale);
        modeled.addModel(model, false);
        modeled.setBaseEntityVisible(false);
    }

    /** Plays {@code animation} (no-op when null or already playing), stopping the previous one. */
    void play(@Nullable String animation) {
        if (animation == null || animation.equals(playing)) return;
        var handler = model.getAnimationHandler();
        if (playing != null) handler.stopAnimation(playing);
        handler.playAnimation(animation, 0.1, 0.1, 1.0, true);
        playing = animation;
    }

    void destroy() {
        modeled.destroy();
        ModelEngineAPI.removeModeledEntity(base);
    }
}
