package com.elementalregalia.registry;

import net.minecraft.world.item.Item;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Server-safe bridge allowing common {@code GeoItem} classes to delegate
 * {@code createGeoRenderer} without importing client-only renderer classes.
 */
public final class GeoRenderBridge {
    private static final Map<Class<? extends Item>, Consumer<Consumer<GeoRenderProvider>>> FACTORIES =
            new ConcurrentHashMap<>();

    private GeoRenderBridge() {
    }

    public static void register(Class<? extends Item> itemClass, Consumer<Consumer<GeoRenderProvider>> factory) {
        FACTORIES.put(itemClass, factory);
    }

    public static void accept(Item item, Consumer<GeoRenderProvider> consumer) {
        Consumer<Consumer<GeoRenderProvider>> factory = FACTORIES.get(item.getClass());
        if (factory != null) {
            factory.accept(consumer);
        }
    }
}
