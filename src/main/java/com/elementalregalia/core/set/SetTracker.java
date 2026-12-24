package com.elementalregalia.core.set;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Central registry and runtime lookup tracker for all {@link ElementalSet} definitions.
 */
public final class SetTracker {
    private static final Map<ResourceLocation, ElementalSet> SETS = new LinkedHashMap<>();

    private SetTracker() {
    }

    public static ElementalSet register(ElementalSet set) {
        SETS.put(set.id(), set);
        return set;
    }

    public static Optional<ElementalSet> get(ResourceLocation id) {
        return Optional.ofNullable(SETS.get(id));
    }

    public static Collection<ElementalSet> all() {
        return Collections.unmodifiableCollection(SETS.values());
    }

    public static Optional<ElementalSet> getActiveSet(LivingEntity entity) {
        for (ElementalSet set : SETS.values()) {
            if (set.isFullSetEquipped(entity)) {
                return Optional.of(set);
            }
        }
        return Optional.empty();
    }

    public static boolean isWearingSet(LivingEntity entity, ResourceLocation setId) {
        ElementalSet set = SETS.get(setId);
        return set != null && set.isFullSetEquipped(entity);
    }
}
