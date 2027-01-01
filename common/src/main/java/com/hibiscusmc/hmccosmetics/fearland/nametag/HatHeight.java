package com.hibiscusmc.hmccosmetics.fearland.nametag;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalDouble;
import java.util.function.Function;

/** How far a hat model worn on the head reaches above the top of the head. */
final class HatHeight {

    private HatHeight() {
    }

    /**
     * Blocks above the top of the head, before the player model's 0.9375 scale. The client draws a head item 0.25 blocks
     * above the neck, at 0.625 of its size, with the model's {@code display.head} transform around the point 8,8,8.
     * The highest corner counts, after the element's own rotation and the head rotation.
     * Empty when the model (or the parent with its geometry) cannot be read; 0 when it has no geometry.
     */
    static @NotNull OptionalDouble aboveHead(@NotNull String modelKey, @NotNull Function<String, JsonObject> models) {
        JsonArray elements = null;
        JsonObject head = null;
        String key = modelKey;
        // A child model's elements and head transform win over its parents'.
        for (int depth = 0; key != null && depth < 8 && (elements == null || head == null); depth++) {
            JsonObject model = models.apply(key);
            if (model == null) {
                // Vanilla parents (item/generated...) are not in our packs and add no geometry.
                if (depth == 0 || elements == null && key.contains(":") && !key.startsWith("minecraft:")) return OptionalDouble.empty();
                break;
            }
            if (elements == null && model.has("elements")) elements = model.getAsJsonArray("elements");
            if (head == null && model.has("display")) head = model.getAsJsonObject("display").getAsJsonObject("head");
            key = model.has("parent") ? model.get("parent").getAsString() : null;
        }
        if (elements == null || elements.isEmpty()) return OptionalDouble.of(0);
        JsonObject transform = head == null ? new JsonObject() : head;
        double[] scale = vector(transform, "scale", 1);
        double[] turn = vector(transform, "rotation", 0);
        double shift = Math.max(-80, Math.min(80, vector(transform, "translation", 0)[1]));
        double top = Double.NEGATIVE_INFINITY;
        for (JsonElement element : elements) {
            JsonObject box = element.getAsJsonObject();
            double[] from = vector(box, "from", 0);
            double[] to = vector(box, "to", 0);
            for (int corner = 0; corner < 8; corner++) {
                double[] point = new double[3];
                for (int axis = 0; axis < 3; axis++) point[axis] = (corner >> axis & 1) == 0 ? from[axis] : to[axis];
                if (box.has("rotation")) rotateElement(point, box.getAsJsonObject("rotation"));
                for (int axis = 0; axis < 3; axis++) point[axis] = (point[axis] - 8) * Math.min(4, scale[axis]);
                // The client applies Z, then Y, then X.
                for (int axis = 2; axis >= 0; axis--) rotate(point, axis, turn[axis]);
                top = Math.max(top, point[1] + shift);
            }
        }
        return OptionalDouble.of(Math.max(0, 0.25 + 0.625 * top / 16 - 0.5));
    }

    /** Both formats: one {@code axis}/{@code angle} (with {@code rescale}), or {@code x}/{@code y}/{@code z}. */
    private static void rotateElement(double[] point, JsonObject rotation) {
        double[] origin = vector(rotation, "origin", 8);
        for (int axis = 0; axis < 3; axis++) point[axis] -= origin[axis];
        if (rotation.has("axis")) {
            int axis = "xyz".indexOf(rotation.get("axis").getAsString());
            double angle = rotation.get("angle").getAsDouble();
            rotate(point, axis, angle);
            if (rotation.has("rescale") && rotation.get("rescale").getAsBoolean()) {
                for (int other = 0; other < 3; other++) if (other != axis) point[other] /= Math.cos(Math.toRadians(angle));
            }
        } else {
            for (int axis = 0; axis < 3; axis++) {
                String name = String.valueOf("xyz".charAt(axis));
                if (rotation.has(name)) rotate(point, axis, rotation.get(name).getAsDouble());
            }
        }
        for (int axis = 0; axis < 3; axis++) point[axis] += origin[axis];
    }

    private static void rotate(double[] point, int axis, double degrees) {
        int a = (axis + 1) % 3;
        int b = (axis + 2) % 3;
        double cos = Math.cos(Math.toRadians(degrees));
        double sin = Math.sin(Math.toRadians(degrees));
        double first = point[a];
        point[a] = first * cos - point[b] * sin;
        point[b] = first * sin + point[b] * cos;
    }

    private static double[] vector(JsonObject object, String name, double fallback) {
        double[] out = {fallback, fallback, fallback};
        if (object.has(name)) for (int i = 0; i < 3; i++) out[i] = object.getAsJsonArray(name).get(i).getAsDouble();
        return out;
    }
}
