package com.elementalregalia.core.combat;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Extensible contract for weapon combat styles (e.g., Samurai Iaijutsu, Viking, Lancer, Shinobi).
 */
public interface CombatStyle {
    ResourceLocation id();

    List<AttackStep> steps();

    default int stepCount() {
        return steps().size();
    }

    default AttackStep getStep(int index) {
        List<AttackStep> list = steps();
        int normalized = Math.floorMod(index, list.size());
        return list.get(normalized);
    }

    int comboResetTicks();

    default boolean supportsSheathing() {
        return false;
    }

    default int autoSheathDelayTicks() {
        return 60;
    }

    default boolean twoHandedGuard() {
        return false;
    }

    default float sheathedDrawDamageMultiplier() {
        return 1.0f;
    }

    default float sheathedDrawBonusReach() {
        return 0.0f;
    }
}
