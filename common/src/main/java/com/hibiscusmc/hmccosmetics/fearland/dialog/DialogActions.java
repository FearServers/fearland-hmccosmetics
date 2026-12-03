package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * What the dialog's action buttons ask of the other FearLand features. The dialog equips and removes cosmetics
 * through the HMCCosmetics API itself; these are the things it cannot do alone:
 * <ul>
 *   <li>{@code use}: the cosmetics of the action slots, EMOTE (play the animation) and EMOJI (show it over the
 *       head), which are used on the spot and never equipped;</li>
 *   <li>{@code summon} / {@code dismiss} / {@code mounted}: the equipped MOUNT.</li>
 * </ul>
 * The integrator wires the real ones with {@link CosmeticsDialog#actions(DialogActions)}: EmoteService.play and
 * EmojiService.show for {@code use}, MountService.summon/dismiss for the mount. Until then {@link Feedback} tells
 * the player the action is not available yet.
 */
public interface DialogActions {

    /** Plays the emote or shows the emoji of {@code cosmetic}; the player has it unlocked. */
    void use(@NotNull Player player, @NotNull FearlandCosmetic cosmetic);

    /** Whether the player's mount is out. */
    boolean mounted(@NotNull Player player);

    /** Puts the player on the mount they have equipped. */
    void summon(@NotNull Player player);

    /** Takes the player off their mount. */
    void dismiss(@NotNull Player player);

    /** The default until the integrator wires the services: says so to the player and does nothing. */
    final class Feedback implements DialogActions {

        private final DialogConfig config;

        Feedback(@NotNull DialogConfig config) {
            this.config = config;
        }

        @Override
        public void use(@NotNull Player player, @NotNull FearlandCosmetic cosmetic) {
            player.sendMessage(config.text("feedback.pending"));
        }

        @Override
        public boolean mounted(@NotNull Player player) {
            return false;
        }

        @Override
        public void summon(@NotNull Player player) {
            player.sendMessage(config.text("feedback.pending"));
        }

        @Override
        public void dismiss(@NotNull Player player) {
            player.sendMessage(config.text("feedback.pending"));
        }
    }
}
