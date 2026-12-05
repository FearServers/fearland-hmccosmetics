package com.hibiscusmc.hmccosmetics.fearland.dialog;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.set.RegistrySet;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Wraps a drawn {@link Sheet} in the native dialog, as the /vip dialog does: the whole page is one drawn body; the
 * dialog has no button row (a dialog list with no dialogs and no exit button) and its title is invisible text, so
 * nothing loose sits over the world.
 */
final class DialogScreen {

    // The client puts a 20-px warning button 10 px right of the title, the pair centered: a title this much
    // narrower than the panel puts the button over the panel's top-right corner.
    private static final int WARNING_BUTTON = 30;

    private DialogScreen() {}

    static @NotNull Dialog dialog(@NotNull DialogArt art, @NotNull DialogConfig config, @NotNull Sheet sheet) {
        Component title = Component.text(config.text("title")).font(art.font())
                .append(art.space(Math.max(0, sheet.width() - WARNING_BUTTON)));
        DialogBase base = DialogBase.builder(title)
                .canCloseWithEscape(true)
                .pause(false)
                .afterAction(DialogBase.DialogAfterAction.NONE)
                .body(List.of(DialogBody.plainMessage(sheet.build(), sheet.bodyWidth())))
                .build();
        return Dialog.create(factory -> factory.empty()
                .base(base)
                .type(DialogType.dialogList(RegistrySet.valueSet(RegistryKey.DIALOG, List.of())).build()));
    }
}
