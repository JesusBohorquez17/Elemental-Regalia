package com.elementalregalia.core.combat;

import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Registry for all {@link CombatStyle} implementations.
 */
public final class CombatStyleRegistry {
    private static final Map<ResourceLocation, CombatStyle> STYLES = new LinkedHashMap<>();

    private CombatStyleRegistry() {
    }

    public static CombatStyle register(CombatStyle style) {
        STYLES.put(style.id(), style);
        return style;
    }

    public static Optional<CombatStyle> get(ResourceLocation id) {
        return Optional.ofNullable(STYLES.get(id));
    }

    public static Collection<CombatStyle> all() {
        return Collections.unmodifiableCollection(STYLES.values());
    }
}
