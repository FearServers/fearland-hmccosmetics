package com.hibiscusmc.hmccosmetics.fearland.preview;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;

import java.util.UUID;
import java.util.function.Function;

/**
 * While a player previews, a click on any virtual entity that is not the preview's own (another plugin's NPC, a mascot
 * built on packets) is cancelled before those plugins see it: Bukkit events never fire for them (CDR-27). Loaded only
 * when PacketEvents is enabled.
 */
final class PreviewGuard extends PacketListenerAbstract {

    private final Function<UUID, PreviewSession> sessions;

    private PreviewGuard(Function<UUID, PreviewSession> sessions) {
        super(PacketListenerPriority.LOW);
        this.sessions = sessions;
    }

    static Object register(java.util.Map<UUID, PreviewFeature.Preview> previews) {
        PreviewGuard guard = new PreviewGuard(id -> {
            PreviewFeature.Preview preview = previews.get(id);
            return preview == null ? null : preview.session;
        });
        PacketEvents.getAPI().getEventManager().registerListener(guard);
        return guard;
    }

    static void unregister(Object guard) {
        if (guard instanceof PreviewGuard g) PacketEvents.getAPI().getEventManager().unregisterListener(g);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.INTERACT_ENTITY || event.getUser() == null) return;
        PreviewSession session = sessions.apply(event.getUser().getUUID());
        if (session == null) return;
        if (!session.isClickable(new WrapperPlayClientInteractEntity(event).getEntityId())) event.setCancelled(true);
    }
}
