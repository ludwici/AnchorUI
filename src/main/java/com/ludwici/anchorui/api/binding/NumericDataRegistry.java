package com.ludwici.anchorui.api.binding;

import com.ludwici.anchorui.api.widget.WidgetContext;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public final class NumericDataRegistry {
    @FunctionalInterface
    public interface Provider {
        double read(WidgetContext context);
    }

    private static final Map<ResourceLocation, Provider> PROVIDERS = new ConcurrentHashMap<>();

    private NumericDataRegistry() {
    }

    public static void register(ResourceLocation id, Provider provider) {
        Objects.requireNonNull(id, "Numeric data id must not be null");
        Objects.requireNonNull(provider, "Numeric data provider must not be null");
        if (PROVIDERS.putIfAbsent(id, provider) != null) {
            throw new IllegalStateException("Anchor UI numeric data provider already registered: " + id);
        }
        try {
            DataValueRegistry.registerNumber(id, provider::read);
        } catch (RuntimeException exception) {
            PROVIDERS.remove(id, provider);
            throw exception;
        }
    }

    public static Optional<Provider> find(ResourceLocation id) {
        return Optional.ofNullable(PROVIDERS.get(id));
    }
}
