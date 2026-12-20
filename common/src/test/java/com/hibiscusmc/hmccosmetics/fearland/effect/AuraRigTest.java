package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/** Spawn, move, hide and remove of a rig against stand-ins of the Bukkit interfaces. */
class AuraRigTest {

    private static final class FakeDisplay {
        boolean valid = true;
        boolean persistent = true;
        boolean visibleByDefault = true;
        int teleports;
    }

    private final List<FakeDisplay> spawned = new ArrayList<>();
    private final List<String> calls = new ArrayList<>();

    private static <T> T fake(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            switch (method.getName()) {
                case "equals": return proxy == args[0];
                case "hashCode": return System.identityHashCode(proxy);
                case "toString": return type.getSimpleName();
                default:
            }
            Object value = handler.invoke(proxy, method, args);
            if (value == null && method.getReturnType() == boolean.class) return false;
            return value;
        }));
    }

    private TextDisplay display() {
        FakeDisplay state = new FakeDisplay();
        spawned.add(state);
        PersistentDataContainer data = fake(PersistentDataContainer.class, (p, m, a) -> null);
        return fake(TextDisplay.class, (p, m, a) -> {
            switch (m.getName()) {
                case "isValid": return state.valid;
                case "remove": state.valid = false; return null;
                case "setPersistent": state.persistent = (boolean) a[0]; return null;
                case "setVisibleByDefault": state.visibleByDefault = (boolean) a[0]; return null;
                case "teleport": state.teleports++; return true;
                case "getPersistentDataContainer": return data;
                default: return null;
            }
        });
    }

    @SuppressWarnings("unchecked")
    private final World world = fake(World.class, (p, m, a) -> switch (m.getName()) {
        case "spawn" -> {
            TextDisplay display = display();
            ((Consumer<TextDisplay>) a[2]).accept(display);
            yield display;
        }
        case "getPlayers" -> List.of();
        default -> null;
    });

    private final Plugin plugin = fake(Plugin.class, (p, m, a) -> null);

    private Player player(String name) {
        UUID id = UUID.randomUUID();
        return fake(Player.class, (p, m, a) -> switch (m.getName()) {
            case "getUniqueId" -> id;
            case "isOnline" -> true;
            case "getWorld" -> world;
            case "showEntity", "hideEntity" -> {
                calls.add(name + " " + m.getName());
                yield null;
            }
            default -> null;
        });
    }

    private static AuraSpec spec() throws IOException {
        return AuraSpec.parse(YamlConfigurationLoader.builder().buildAndLoadString("""
            layers:
              - {text: a, count: 12}
              - {text: b, count: 12, frames: [b, c]}
            """), message -> { });
    }

    private Location feet(double x) {
        return new Location(world, x, 64, 0);
    }

    @Test
    void spawnsCappedNonPersistentDisplaysAndRemovesThemAll() throws IOException {
        AuraRig rig = AuraRig.open(plugin, "t", spec(), feet(0), null, player("owner"), false, 320);
        assertEquals(AuraSpec.MAX_ENTITIES, rig.entities());
        assertEquals(AuraSpec.MAX_ENTITIES, spawned.size());
        assertTrue(spawned.stream().noneMatch(d -> d.persistent));
        rig.tick(feet(0));
        rig.tick(feet(0)); // standing still keeps animating
        assertTrue(spawned.stream().allMatch(d -> d.teleports == 2));
        assertTrue(calls.isEmpty(), "everyone sees it, the wearer included");
        rig.close();
        assertTrue(spawned.stream().noneMatch(d -> d.valid));
        assertEquals(0, rig.entities());
        rig.close();
    }

    @Test
    void theServerAllowanceLimitsTheDisplays() throws IOException {
        AuraRig rig = AuraRig.open(plugin, "t", spec(), feet(0), null, player("owner"), false, 5);
        assertEquals(5, rig.entities());
        rig.close();
    }

    @Test
    void aPreviewIsVisibleToItsViewerOnly() throws IOException {
        AuraRig.open(plugin, "t", spec(), feet(0), player("viewer"), null, false, 16);
        assertTrue(spawned.stream().noneMatch(d -> d.visibleByDefault));
        assertEquals(16, calls.stream().filter("viewer showEntity"::equals).count());
    }

    @Test
    void theWearerCanBeExcluded() throws IOException {
        AuraRig.open(plugin, "t", spec(), feet(0), null, player("owner"), true, 16);
        assertEquals(16, calls.stream().filter("owner hideEntity"::equals).count());
    }

    @Test
    void teleportsAndRemovedDisplaysAskForARespawn() throws IOException {
        AuraRig rig = AuraRig.open(plugin, "t", spec(), feet(0), null, player("owner"), false, 16);
        assertTrue(rig.healthy(feet(10))); // elytra or riptide
        assertFalse(rig.healthy(feet(40)));
        assertFalse(rig.healthy(new Location(null, 0, 64, 0)));
        spawned.getFirst().valid = false;
        assertFalse(rig.healthy(feet(0)));
    }
    @Test
    void walkingIsDetectedAndSettlesAfterAShortStop() {
        int left = AuraRig.walking(0, 0.4, 0);
        assertEquals(AuraRig.SETTLE_UPDATES, left);
        for (int i = 1; i < AuraRig.SETTLE_UPDATES; i++) left = AuraRig.walking(left, 0, 0.05);
        assertEquals(1, left);
        assertEquals(0, AuraRig.walking(left, 0, 0));
    }
}
