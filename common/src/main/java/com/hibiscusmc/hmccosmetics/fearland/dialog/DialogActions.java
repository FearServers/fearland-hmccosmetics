package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.emote.EmoteService;
import com.hibiscusmc.hmccosmetics.fearland.mount.MountService;
import com.hibiscusmc.hmccosmetics.fearland.spray.EmojiService;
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

    /** The real actions: the emote, emoji and mount services of the entity features. */
    final class Services implements DialogActions {

        @Override
        public void use(@NotNull Player player, @NotNull FearlandCosmetic cosmetic) {
            if (cosmetic.getSlot() == CosmeticSlot.EMOJI) {
                EmojiService.show(player, cosmetic);
            } else {
                EmoteService.play(player, cosmetic);
            }
        }

        @Override
        public boolean mounted(@NotNull Player player) {
            return MountService.isMounted(player);
        }

        @Override
        public void summon(@NotNull Player player) {
            MountService.summon(player);
        }

        @Override
        public void dismiss(@NotNull Player player) {
            MountService.dismiss(player);
        }
    }
}
