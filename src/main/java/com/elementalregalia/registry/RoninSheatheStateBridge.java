package com.elementalregalia.registry;

import net.minecraft.world.entity.LivingEntity;

import java.util.function.Predicate;

/**
 * Bridge for querying whether an entity's signature weapon is currently sheathed.
 * Defaults to {@code false} (drawn when held) in Hito 2; Hito 3 wires {@code RoninPlayerData#isSheathed}.
 */
public final class RoninSheatheStateBridge {
    private static volatile Predicate<LivingEntity> sheathedPredicate = entity -> false;

    private RoninSheatheStateBridge() {
    }

    public static void setSheathedPredicate(Predicate<LivingEntity> predicate) {
        sheathedPredicate = predicate != null ? predicate : (entity -> false);
    }

    public static boolean isSheathed(LivingEntity entity) {
        return sheathedPredicate.test(entity);
    }
}
