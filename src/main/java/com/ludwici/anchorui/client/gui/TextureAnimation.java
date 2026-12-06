package com.ludwici.anchorui.client.gui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

record TextureAnimation(int u, int v, int width, int height, int frameCount, int frameDuration, boolean loop, Direction direction) {
    enum Direction {
        VERTICAL, HORIZONTAL
    }

    static TextureAnimation parse(JsonObject settings, int textureWidth, int textureHeight, int u, int v) {
        JsonObject animation = new JsonObject();
        if (settings.has("textureAnimation")) {
            JsonElement value = settings.get("textureAnimation");
            if (!value.isJsonObject()) {
                throw new IllegalArgumentException("textureAnimation must be an object");
            }
            animation = value.getAsJsonObject();
        }
        int count = integer(animation, "frameCount", 1);
        int duration = integer(animation, "frameDuration", 100);
        if (count < 1 || duration < 1) {
            throw new IllegalArgumentException("Texture animation frameCount and frameDuration must be positive");
        }
        Direction direction = Direction.VERTICAL;
        if (animation.has("direction")) {
            JsonElement value = animation.get("direction");
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
                throw new IllegalArgumentException("Texture animation direction must be vertical or horizontal");
            }
            direction = switch (value.getAsString()) {
                case "vertical" -> Direction.VERTICAL;
                case "horizontal" -> Direction.HORIZONTAL;
                default -> throw new IllegalArgumentException("Texture animation direction must be vertical or horizontal");
            };
        }
        boolean loop = true;
        if (animation.has("loop")) {
            JsonElement value = animation.get("loop");
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
                throw new IllegalArgumentException("Texture animation loop must be a boolean");
            }
            loop = value.getAsBoolean();
        }
        if (textureWidth <= 0 || textureHeight <= 0 || u < 0 || v < 0 || u >= textureWidth || v >= textureHeight) {
            throw new IllegalArgumentException("Invalid image texture dimensions or UV origin");
        }
        int availableWidth = textureWidth - u;
        int availableHeight = textureHeight - v;
        int width = integer(settings, "regionWidth", 0);
        int height = integer(settings, "regionHeight", 0);
        if (width == 0) {
            width = direction == Direction.HORIZONTAL ? availableWidth / count : availableWidth;
        }
        if (height == 0) {
            height = direction == Direction.VERTICAL ? availableHeight / count : availableHeight;
        }
        long totalWidth = (long) width * (direction == Direction.HORIZONTAL ? count : 1);
        long totalHeight = (long) height * (direction == Direction.VERTICAL ? count : 1);
        if (width <= 0 || height <= 0 || totalWidth > availableWidth || totalHeight > availableHeight) {
            throw new IllegalArgumentException("Texture animation frames exceed the source texture bounds; check frameCount, direction and region size");
        }
        return new TextureAnimation(u, v, width, height, count, duration, loop, direction);
    }

    private static int integer(JsonObject object, String key, int fallback) {
        if (!object.has(key)) {
            return fallback;
        }
        JsonElement value = object.get(key);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException(key + " must be an integer");
        }
        try {
            return value.getAsBigDecimal().intValueExact();
        } catch (ArithmeticException | NumberFormatException exception) {
            throw new IllegalArgumentException(key + " must be an integer", exception);
        }
    }

    int frameIndex(long elapsedMillis) {
        long frame = Math.max(0L, elapsedMillis) / frameDuration;
        return loop ? (int) (frame % frameCount) : (int) Math.min(frame, frameCount - 1L);
    }

    int frameU(int frame) {
        return u + (direction == Direction.HORIZONTAL ? frame * width : 0);
    }

    int frameV(int frame) {
        return v + (direction == Direction.VERTICAL ? frame * height : 0);
    }
}
