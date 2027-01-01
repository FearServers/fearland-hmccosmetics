package com.hibiscusmc.hmccosmetics.fearland.nametag;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.NotNull;

import java.util.function.Function;

/** How far a hat model worn on the head reaches above the top of the head. */
final class HatHeight {

    private HatHeight() {
    }

    /**
     * Blocks above the top of the head, before the player model's 0.9375 scale. The client draws a head item 0.25 blocks
     * above the neck, at 0.625 of its size, with the model's {@code display.head} transform around the point 8,8,8.
     * 0 when the model is missing or has no geometry.
     * shortcut: element and display rotations are ignored, add them if a tilted hat covers the name.
     */
    static double aboveHead(@NotNull String modelKey, @NotNull Function<String, JsonObject> models) {
        JsonArray elements = null;
        JsonObject head = null;
        String key = modelKey;
        // A child model's elements and head transform win over its parents'.
        for (int depth = 0; key != null && depth < 8 && (elements == null || head == null); depth++) {
            JsonObject model = models.apply(key);
            if (model == null) break;
            if (elements == null && model.has("elements")) elements = model.getAsJsonArray("elements");
            if (head == null && model.has("display")) head = model.getAsJsonObject("display").getAsJsonObject("head");
            key = model.has("parent") ? model.get("parent").getAsString() : null;
        }
        if (elements == null || elements.isEmpty()) return 0;
        double top = Double.NEGATIVE_INFINITY;
        for (JsonElement element : elements) {
            JsonObject box = element.getAsJsonObject();
            top = Math.max(top, Math.max(y(box, "from", 0), y(box, "to", 0)));
        }
        double scale = head == null ? 1 : Math.min(4, y(head, "scale", 1));
        double shift = head == null ? 0 : Math.max(-80, Math.min(80, y(head, "translation", 0)));
        return Math.max(0, 0.25 + 0.625 * (shift + scale * (top - 8)) / 16 - 0.5);
    }

    private static double y(JsonObject object, String name, double fallback) {
        return object.has(name) ? object.getAsJsonArray(name).get(1).getAsDouble() : fallback;
    }
}
